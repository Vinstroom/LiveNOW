package com.celllock.app.scale

import java.util.Locale

data class ParsedScaleReading(
    val weightKg: Double,
    val impedanceOhm: Double,
    val isStabilized: Boolean,
    val protocolTag: String,
    val rawHex: String
)

/**
 * Pure Kotlin parser for OKOK / Chipsea BLE Smart Scale broadcast advertisements
 * (0xCA Chipsea V10/V11/V20/V25/V26, 0xC0 OkOkV2Broadcast) plus standard 0x181B / 0x181D frames.
 */
object OkokBleParser {

    private val KNOWN_NAME_TOKENS = listOf(
        "okok",
        "chipsea",
        "yoda",
        "lfscale",
        "qn-scale",
        "health scale",
        "bfscale",
        "electronic scale",
        "body fat",
        "adv",
        "cs-"
    )

    fun isLikelyScaleName(deviceName: String?): Boolean {
        if (deviceName.isNullOrBlank()) return false
        val lower = deviceName.lowercase(Locale.US)
        return KNOWN_NAME_TOKENS.any { lower.contains(it) }
    }

    /**
     * Parses Android ScanRecord manufacturerSpecificData entry.
     * Android puts the first 2 bytes of the 0xFF AD field into [companyId] (little-endian),
     * so we reconstruct `[lowByte, highByte, ...data]` before inspecting protocol headers.
     */
    fun parseManufacturerData(companyId: Int, data: ByteArray): ParsedScaleReading? {
        if (data.isEmpty()) return null
        val full = ByteArray(data.size + 2)
        full[0] = (companyId and 0xFF).toByte()
        full[1] = ((companyId ushr 8) and 0xFF).toByte()
        data.copyInto(full, destinationOffset = 2)

        return parseRawFrame(full) ?: parseRawFrame(data)
    }

    fun parseRawFrame(frame: ByteArray): ParsedScaleReading? {
        if (frame.size < 8) return null
        val b0 = frame[0].toInt() and 0xFF
        val b1 = frame[1].toInt() and 0xFF

        return when {
            b0 == 0xCA -> parseChipseaCaFrame(frame)
            b0 == 0xC0 -> parseOkokC0Frame(frame)
            // Some Chipsea firmwares wrap under 0xF0 0xFF before 0xCA/0xC0 or payload
            b0 == 0xF0 && b1 == 0xFF && frame.size >= 10 -> parseRawFrame(frame.copyOfRange(2, frame.size))
            else -> null
        }
    }

    /**
     * Parses Bluetooth SIG 0x181B (Body Composition / Mi Scale 2) or 0x181D service data.
     */
    fun parseServiceData(uuidShort: Int, data: ByteArray): ParsedScaleReading? {
        if (uuidShort == 0x181B && data.size >= 13) {
            val ctrl1 = data[1].toInt() and 0xFF
            val isStabilized = (ctrl1 and 0x20) != 0
            val hasImpedance = (ctrl1 and 0x02) != 0
            val rawImpedance = ((data[10].toInt() and 0xFF) shl 8) or (data[9].toInt() and 0xFF)
            val rawWeight = ((data[12].toInt() and 0xFF) shl 8) or (data[11].toInt() and 0xFF)
            val isCattyOrLb = (data[0].toInt() and 0x01) != 0
            val weightKg = if (isCattyOrLb) (rawWeight / 100.0) * 0.453592 else rawWeight / 200.0
            if (weightKg !in 2.0..260.0) return null
            val impedance = if (hasImpedance && rawImpedance in 100..2500) rawImpedance.toDouble() else 0.0
            return ParsedScaleReading(
                weightKg = round1(weightKg),
                impedanceOhm = impedance,
                isStabilized = isStabilized,
                protocolTag = "BLE-181B",
                rawHex = toHex(data)
            )
        }
        return null
    }

    /**
     * Chipsea Broadcast Frame (0xCA header):
     * Variants observed in com.chipsea.btcontrol.en (chipseaBroadcastFrame):
     * - V20/V25/V26 (0xCA, 0x20/0x25/0x26, len, ..., prop, status, seq, weightHi, weightLo, [impHi, impLo], xor)
     * - V10/V11 (0xCA, 0x10/0x11, len, weightHi, weightLo, ...)
     */
    private fun parseChipseaCaFrame(frame: ByteArray): ParsedScaleReading? {
        val version = frame[1].toInt() and 0xFF
        val hex = toHex(frame)

        // V20 / V25 / V26 extended Chipsea broadcast (13..20 bytes)
        if (frame.size >= 13 && (version == 0x20 || version == 0x25 || version == 0x26 || version == 0x21)) {
            val prop = frame[7].toInt() and 0xFF
            val statusByte = frame[8].toInt() and 0xFF
            // Status bit 0 or prop lock bit indicates stabilized reading
            val isStabilized = (statusByte and 0x01) != 0 || (prop and 0x01) != 0

            // Weight at bytes 10..11 (big-endian) for standard 0xCA 0x20 0x0B layout,
            // fallback to 8..9 if 10..11 is out of physiological range.
            val rawW10 = readU16BE(frame, 10)
            val rawW8 = readU16BE(frame, 8)
            val precisionDiv = decodeChipseaDivisor(prop)

            val candidate10 = convertWeightUnit(rawW10, precisionDiv, prop)
            val candidate8 = convertWeightUnit(rawW8, precisionDiv, prop)

            val (weightKg, impOffset) = when {
                candidate10 in 5.0..250.0 -> candidate10 to 12
                candidate8 in 5.0..250.0 -> candidate8 to 10
                else -> return null
            }

            val impedanceOhm = if (frame.size >= impOffset + 2) {
                val rawImp = readU16BE(frame, impOffset)
                decodeImpedance(rawImp)
            } else {
                0.0
            }

            return ParsedScaleReading(
                weightKg = round1(weightKg),
                impedanceOhm = impedanceOhm,
                isStabilized = isStabilized,
                protocolTag = "OKOK-CA${version.toString(16).uppercase(Locale.US)}",
                rawHex = hex
            )
        }

        // V10 / V11 compact Chipsea broadcast (11+ bytes)
        if (frame.size >= 11) {
            val prop = frame[3].toInt() and 0xFF
            val isStabilized = (prop and 0x01) != 0 || (frame[4].toInt() and 0x01) != 0
            val rawW = readU16BE(frame, 5)
            val div = decodeChipseaDivisor(prop)
            val weightKg = convertWeightUnit(rawW, div, prop)
            if (weightKg !in 5.0..250.0) return null

            val impedanceOhm = if (frame.size >= 9) {
                decodeImpedance(readU16BE(frame, 7))
            } else {
                0.0
            }

            return ParsedScaleReading(
                weightKg = round1(weightKg),
                impedanceOhm = impedanceOhm,
                isStabilized = isStabilized,
                protocolTag = "OKOK-CA${version.toString(16).uppercase(Locale.US)}",
                rawHex = hex
            )
        }

        return null
    }

    /**
     * OKOK V2 Broadcast (0xC0 header):
     * [0]=0xC0, [1]=seq, [2..3]=weight (BE), [4..5]=impedance (BE), [6..7]=productId, [8]=flags
     */
    private fun parseOkokC0Frame(frame: ByteArray): ParsedScaleReading? {
        if (frame.size < 9) return null
        val rawWeight = readU16BE(frame, 2)
        val rawImpedance = readU16BE(frame, 4)
        val flags = frame[8].toInt() and 0xFF

        val isStabilized = (flags and 0x01) != 0 || rawImpedance > 0
        val divisor = if (rawWeight > 2500) 100.0 else 10.0
        val weightKg = convertWeightUnit(rawWeight, divisor, flags)
        if (weightKg !in 5.0..250.0) return null

        val impedanceOhm = decodeImpedance(rawImpedance)

        return ParsedScaleReading(
            weightKg = round1(weightKg),
            impedanceOhm = impedanceOhm,
            isStabilized = isStabilized,
            protocolTag = "OKOK-C0",
            rawHex = toHex(frame)
        )
    }

    private fun decodeChipseaDivisor(prop: Int): Double {
        // Chipsea scaleProperty bits 1..2: 00 = /10, 01 = /1, 10 = /100
        return when ((prop ushr 1) and 0x03) {
            2 -> 100.0
            else -> 10.0
        }
    }

    private fun convertWeightUnit(raw: Int, divisor: Double, prop: Int): Double {
        if (raw <= 0) return 0.0
        val scaled = if (divisor == 10.0 && raw > 2500) raw / 100.0 else raw / divisor
        // Bits 3..4 encode unit in Chipsea: 00=kg, 01=jin(0.5kg), 10=lb
        return when ((prop ushr 3) and 0x03) {
            1 -> scaled * 0.5
            2 -> scaled * 0.45359237
            else -> scaled
        }
    }

    private fun decodeImpedance(raw: Int): Double {
        return when {
            raw in 1500..15000 -> round1(raw / 10.0)
            raw in 150..1499 -> raw.toDouble()
            else -> 0.0
        }
    }

    private fun readU16BE(bytes: ByteArray, offset: Int): Int {
        return ((bytes[offset].toInt() and 0xFF) shl 8) or (bytes[offset + 1].toInt() and 0xFF)
    }

    private fun round1(v: Double): Double = kotlin.math.round(v * 10.0) / 10.0

    fun toHex(bytes: ByteArray): String =
        bytes.joinToString(" ") { String.format(Locale.US, "%02X", it.toInt() and 0xFF) }
}
