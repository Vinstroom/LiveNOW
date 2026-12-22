package com.celllock.app.scale

import java.util.Locale

/**
 * One decoded advertisement from the scale.
 *
 * @property isStabilized the scale's own "final / locked" flag. Only meaningful when [hasFinalFlag].
 * @property hasFinalFlag whether this protocol reports a lock flag at all. Protocols without one
 *   (V11, VF0) need time-based stability detection in [ScaleMeasurementSession].
 * @property verified the frame proved it comes from a real OKOK scale (valid checksum, embedded
 *   MAC that matches the advertiser, or the SIG body-composition service). Unverified frames are
 *   only trusted from a device whose name looks like a scale or that is already paired.
 */
data class ParsedScaleReading(
    val weightKg: Double,
    val impedanceOhm: Double,
    val isStabilized: Boolean,
    val protocolTag: String,
    val rawHex: String,
    val hasFinalFlag: Boolean = true,
    val verified: Boolean = false
)

/**
 * Pure Kotlin parser for OKOK / Chipsea BLE broadcast scales.
 *
 * Byte layouts follow openScale's OkOkHandler (the reference open-source decoder). Android's
 * ScanRecord splits the first two bytes of the manufacturer AD field into the company id
 * (little-endian), so every index below is relative to the payload AFTER those two bytes:
 *
 * - V20 (company 0x20CA, header `CA 20`): [6]=flags (bit0 final, bit2 → /100 else /10),
 *   [8..9]=weight BE, [10..11]=impedance BE ×10, [12]=XOR checksum seeded with 0x20 over [0..11].
 * - V11 (company 0x11CA): [3..4]=weight BE, [9]=props (bits1-2 resolution, bits3-4 unit),
 *   [16]=XOR checksum seeded with 0xCA^0x11 over [0..15]. No final flag, no impedance.
 * - VF0 (company 0xF0FF): [2..3]=weight LE /10. No flag, no checksum.
 * - C0 (company low byte 0xC0): [0..1]=weight BE, [2..3]=impedance BE ×10, [6]=attrib
 *   (bit0 stable, bits1-2 resolution, bits3-4 unit), [7..12]=advertiser MAC.
 * - SIG 0x181B body composition service data (Mi-scale style).
 */
object OkokBleParser {

    private const val MANUF_V20 = 0x20CA
    private const val MANUF_V11 = 0x11CA
    private const val MANUF_VF0 = 0xF0FF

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
        "bb-am",
        "mibfs",
        "mi scale",
        "cs-"
    )

    fun isLikelyScaleName(deviceName: String?): Boolean {
        if (deviceName.isNullOrBlank()) return false
        val lower = deviceName.lowercase(Locale.US).trim()
        return lower == "adv" || KNOWN_NAME_TOKENS.any { lower.contains(it) }
    }

    /**
     * Parses one manufacturerSpecificData entry. [mac] (the advertiser address) lets C0 frames
     * prove their origin through the MAC they embed.
     */
    fun parseManufacturerData(companyId: Int, data: ByteArray, mac: String? = null): ParsedScaleReading? {
        if (data.isEmpty()) return null
        return when {
            companyId == MANUF_V20 -> parseV20(data)
            companyId == MANUF_V11 -> parseV11(data)
            companyId == MANUF_VF0 -> parseVF0(data)
            (companyId and 0xFF) == 0xC0 -> parseC0(data, mac)
            // Some firmwares repeat the header inside the payload.
            data.size >= 3 && u8(data, 0) == 0xCA && u8(data, 1) == 0x20 ->
                parseV20(data.copyOfRange(2, data.size))
            else -> null
        }
    }

    /** Parses a full frame that still carries its 2 header bytes (e.g. `CA 20 …`). */
    fun parseRawFrame(frame: ByteArray, mac: String? = null): ParsedScaleReading? {
        if (frame.size < 4) return null
        val companyId = u8(frame, 0) or (u8(frame, 1) shl 8)
        return parseManufacturerData(companyId, frame.copyOfRange(2, frame.size), mac)
    }

    /** Parses Bluetooth SIG 0x181B (Body Composition / Mi Scale 2) service data. */
    fun parseServiceData(uuidShort: Int, data: ByteArray): ParsedScaleReading? {
        if (uuidShort != 0x181B || data.size < 13) return null
        val ctrl1 = u8(data, 1)
        val isStabilized = (ctrl1 and 0x20) != 0
        val hasImpedance = (ctrl1 and 0x02) != 0
        val rawImpedance = (u8(data, 10) shl 8) or u8(data, 9)
        val rawWeight = (u8(data, 12) shl 8) or u8(data, 11)
        val isLb = (u8(data, 0) and 0x01) != 0
        val weightKg = if (isLb) (rawWeight / 100.0) * 0.45359237 else rawWeight / 200.0
        if (weightKg !in MIN_KG..MAX_KG) return null
        val impedance = if (hasImpedance && rawImpedance in 100..2500) rawImpedance.toDouble() else 0.0
        return ParsedScaleReading(
            weightKg = round2(weightKg),
            impedanceOhm = impedance,
            isStabilized = isStabilized,
            protocolTag = "BLE-181B",
            rawHex = toHex(data),
            hasFinalFlag = true,
            verified = true
        )
    }

    private fun parseV20(data: ByteArray): ParsedScaleReading? {
        if (data.size < 13) return null
        var checksum = 0x20
        for (i in 0 until 12) checksum = checksum xor u8(data, i)
        if ((checksum and 0xFF) != u8(data, 12)) return null

        val flags = u8(data, 6)
        val divider = if ((flags and 0x04) != 0) 100.0 else 10.0
        val weightKg = u16be(data, 8) / divider
        if (weightKg !in MIN_KG..MAX_KG) return null

        return ParsedScaleReading(
            weightKg = round2(weightKg),
            impedanceOhm = decodeImpedance(u16be(data, 10)),
            isStabilized = (flags and 0x01) != 0,
            protocolTag = "OKOK-V20",
            rawHex = toHex(data),
            hasFinalFlag = true,
            verified = true
        )
    }

    private fun parseV11(data: ByteArray): ParsedScaleReading? {
        if (data.size < 17) return null
        var checksum = 0xCA xor 0x11
        for (i in 0 until 16) checksum = checksum xor u8(data, i)
        if ((checksum and 0xFF) != u8(data, 16)) return null

        val props = u8(data, 9)
        val weightKg = decodeWeight(u8(data, 3), u8(data, 4), props) ?: return null
        if (weightKg !in MIN_KG..MAX_KG) return null

        return ParsedScaleReading(
            weightKg = round2(weightKg),
            impedanceOhm = 0.0,
            isStabilized = false,
            protocolTag = "OKOK-V11",
            rawHex = toHex(data),
            hasFinalFlag = false,
            verified = true
        )
    }

    private fun parseVF0(data: ByteArray): ParsedScaleReading? {
        if (data.size < 4) return null
        val weightKg = ((u8(data, 3) shl 8) or u8(data, 2)) / 10.0
        if (weightKg !in MIN_KG..MAX_KG) return null
        return ParsedScaleReading(
            weightKg = round2(weightKg),
            impedanceOhm = 0.0,
            isStabilized = false,
            protocolTag = "OKOK-VF0",
            rawHex = toHex(data),
            hasFinalFlag = false,
            verified = false
        )
    }

    private fun parseC0(data: ByteArray, mac: String?): ParsedScaleReading? {
        if (data.size < 7) return null
        val attrib = u8(data, 6)
        val weightKg = decodeWeight(u8(data, 0), u8(data, 1), attrib) ?: return null
        if (weightKg !in MIN_KG..MAX_KG) return null

        return ParsedScaleReading(
            weightKg = round2(weightKg),
            impedanceOhm = decodeImpedance(u16be(data, 2)),
            isStabilized = (attrib and 0x01) != 0,
            protocolTag = "OKOK-C0",
            rawHex = toHex(data),
            hasFinalFlag = true,
            verified = embedsMac(data, 7, mac)
        )
    }

    /** Resolution in bits 1-2 and unit in bits 3-4 of the Chipsea property byte. */
    private fun decodeWeight(msb: Int, lsb: Int, props: Int): Double? {
        val divider = when ((props ushr 1) and 0x03) {
            1 -> 1.0
            2 -> 100.0
            else -> 10.0
        }
        val raw = (msb shl 8) or lsb
        return when ((props ushr 3) and 0x03) {
            0 -> raw / divider // kg
            1 -> raw / (divider * 2.0) // jin
            2 -> raw / divider * 0.45359237 // lb
            3 -> msb * 6.35029318 + (lsb / divider) * 0.45359237 // st:lb
            else -> null
        }
    }

    /** OKOK broadcasts impedance in tenths of an ohm; anything outside a body range means "not measured yet". */
    private fun decodeImpedance(raw: Int): Double {
        val ohm = raw / 10.0
        return if (ohm in 100.0..2000.0) round1(ohm) else 0.0
    }

    private fun embedsMac(data: ByteArray, offset: Int, mac: String?): Boolean {
        if (mac.isNullOrBlank() || data.size < offset + 6) return false
        val parts = mac.split(':')
        if (parts.size != 6) return false
        return parts.indices.all { i -> parts[i].toIntOrNull(16) == u8(data, offset + i) }
    }

    private const val MIN_KG = 5.0
    private const val MAX_KG = 250.0

    private fun u8(bytes: ByteArray, i: Int): Int = bytes[i].toInt() and 0xFF

    private fun u16be(bytes: ByteArray, offset: Int): Int = (u8(bytes, offset) shl 8) or u8(bytes, offset + 1)

    private fun round1(v: Double): Double = kotlin.math.round(v * 10.0) / 10.0

    private fun round2(v: Double): Double = kotlin.math.round(v * 100.0) / 100.0

    fun toHex(bytes: ByteArray): String =
        bytes.joinToString(" ") { String.format(Locale.US, "%02X", it.toInt() and 0xFF) }
}
