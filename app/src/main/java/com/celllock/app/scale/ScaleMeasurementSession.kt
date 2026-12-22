package com.celllock.app.scale

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.round

enum class ScalePhase { SEARCHING, WEIGHING, LOCKED, IMPEDANCE, DONE }

sealed interface ScaleSessionEvent {
    data class Progress(
        val phase: ScalePhase,
        val weightKg: Double,
        val impedanceOhm: Double,
        val secondsLeft: Int?,
        val deviceName: String?,
        val mac: String?,
        val protocolTag: String,
        val rawHex: String
    ) : ScaleSessionEvent

    data class Final(
        val reading: ParsedScaleReading,
        val deviceName: String?,
        val mac: String?,
        val framesUsed: Int
    ) : ScaleSessionEvent
}

/**
 * Turns the stream of scale advertisements into ONE trustworthy measurement, the way the OKOK
 * app does: it ignores the weight while it settles, waits for the scale's own lock flag, then keeps
 * listening while the scale measures impedance (body composition) and only finishes once that
 * value arrived and repeated for a moment. If impedance never shows up (socks, stepped off early,
 * scale without BIA) it falls back to the locked weight after [impedanceWaitMs].
 *
 * Pure Kotlin with an injected clock so it can be unit tested. Not thread safe: feed it from one
 * thread (BLE scan callbacks arrive on the main looper).
 */
class ScaleMeasurementSession(
    private val pairedMac: String? = null,
    private val impedanceWaitMs: Long = 12_000,
    private val settleMs: Long = 2_000,
    private val noFlagStableMs: Long = 3_000,
    private val silenceMs: Long = 6_000,
    private val maxJumpKg: Double = 0.5
) {
    var phase: ScalePhase = ScalePhase.SEARCHING
        private set
    var lastFrameAtMs: Long = -1L
        private set

    private var lockedMac: String? = null
    private var deviceName: String? = null
    private var lockedAtMs = -1L
    private var impedanceAtMs = -1L
    private var lastReading: ParsedScaleReading? = null
    private val finalFrames = mutableListOf<ParsedScaleReading>()

    // Time-based stability for protocols without a lock flag.
    private var stableRefKg = Double.NaN
    private var stableSinceMs = -1L

    fun onFrame(reading: ParsedScaleReading, mac: String?, name: String?, nowMs: Long): ScaleSessionEvent? {
        if (phase == ScalePhase.DONE) return null
        val isPaired = mac != null && pairedMac != null && mac.equals(pairedMac, ignoreCase = true)
        val trusted = reading.verified || isPaired || OkokBleParser.isLikelyScaleName(name)
        if (!trusted) return null

        if (lockedMac == null && phase == ScalePhase.SEARCHING) {
            lockedMac = mac
        } else if (!mac.equals(lockedMac, ignoreCase = true)) {
            val lockedIsPaired = pairedMac != null && lockedMac.equals(pairedMac, ignoreCase = true)
            if (!isPaired || lockedIsPaired) return null
            // The paired scale showed up after we latched onto another one: switch to it.
            resetMeasurement()
            lockedMac = mac
        }

        lastFrameAtMs = nowMs
        if (name != null) deviceName = name
        lastReading = reading

        val isFinal = if (reading.hasFinalFlag) {
            reading.isStabilized
        } else {
            if (stableRefKg.isNaN() || abs(reading.weightKg - stableRefKg) > 0.1) {
                stableRefKg = reading.weightKg
                stableSinceMs = nowMs
                finalFrames.clear()
            }
            nowMs - stableSinceMs >= noFlagStableMs
        }

        if (!isFinal) {
            if (phase == ScalePhase.LOCKED || phase == ScalePhase.IMPEDANCE) {
                // Brief unlocked frames while the scale measures impedance are normal; a real
                // weight change means the person moved or stepped on again.
                if (abs(reading.weightKg - medianWeight()) > maxJumpKg) {
                    resetMeasurement()
                    phase = ScalePhase.WEIGHING
                }
            } else {
                phase = ScalePhase.WEIGHING
            }
            if (!reading.hasFinalFlag && phase == ScalePhase.WEIGHING) finalFrames.add(reading)
            return progress(nowMs)
        }

        if (phase != ScalePhase.LOCKED && phase != ScalePhase.IMPEDANCE) {
            phase = ScalePhase.LOCKED
            lockedAtMs = nowMs
            if (reading.hasFinalFlag) finalFrames.clear()
        } else if (finalFrames.isNotEmpty() && abs(reading.weightKg - medianWeight()) > maxJumpKg) {
            // Locked again at a different weight: start the lock over.
            finalFrames.clear()
            impedanceAtMs = -1L
            lockedAtMs = nowMs
            phase = ScalePhase.LOCKED
        }
        finalFrames.add(reading)

        if (!reading.hasFinalFlag) {
            // V11 / VF0 never report impedance: a few seconds of identical weight is the result.
            return finish()
        }
        if (reading.impedanceOhm > 0.0 && impedanceAtMs < 0) {
            impedanceAtMs = nowMs
            phase = ScalePhase.IMPEDANCE
        }
        return checkDone(nowMs) ?: progress(nowMs)
    }

    /** Call periodically (e.g. every 500 ms) so timeouts fire even when frames stop arriving. */
    fun onTick(nowMs: Long): ScaleSessionEvent? {
        if (phase != ScalePhase.LOCKED && phase != ScalePhase.IMPEDANCE) return null
        return checkDone(nowMs) ?: progress(nowMs)
    }

    private fun checkDone(nowMs: Long): ScaleSessionEvent? {
        if (finalFrames.isEmpty()) return null
        val impedanceSettled = phase == ScalePhase.IMPEDANCE && nowMs - impedanceAtMs >= settleMs
        val waitedEnough = phase == ScalePhase.LOCKED && nowMs - lockedAtMs >= impedanceWaitMs
        val wentSilent = lastFrameAtMs >= 0 && nowMs - lastFrameAtMs >= silenceMs
        return if (impedanceSettled || waitedEnough || wentSilent) finish() else null
    }

    private fun finish(): ScaleSessionEvent.Final {
        phase = ScalePhase.DONE
        val last = finalFrames.last()
        val impedances = finalFrames.map { it.impedanceOhm }.filter { it > 0.0 }
        val aggregated = last.copy(
            weightKg = round(medianWeight() * 10.0) / 10.0,
            impedanceOhm = if (impedances.isEmpty()) 0.0 else round(median(impedances) * 10.0) / 10.0,
            isStabilized = true
        )
        return ScaleSessionEvent.Final(aggregated, deviceName, lockedMac, finalFrames.size)
    }

    private fun progress(nowMs: Long): ScaleSessionEvent.Progress {
        val reading = lastReading!!
        val impedances = finalFrames.map { it.impedanceOhm }.filter { it > 0.0 }
        val secondsLeft = when (phase) {
            ScalePhase.LOCKED -> ceil((impedanceWaitMs - (nowMs - lockedAtMs)).coerceAtLeast(0) / 1000.0).toInt()
            ScalePhase.IMPEDANCE -> ceil((settleMs - (nowMs - impedanceAtMs)).coerceAtLeast(0) / 1000.0).toInt()
            else -> null
        }
        val shownWeight = if (phase == ScalePhase.LOCKED || phase == ScalePhase.IMPEDANCE) {
            medianWeight()
        } else {
            reading.weightKg
        }
        return ScaleSessionEvent.Progress(
            phase = phase,
            weightKg = round(shownWeight * 10.0) / 10.0,
            impedanceOhm = if (impedances.isEmpty()) 0.0 else median(impedances),
            secondsLeft = secondsLeft,
            deviceName = deviceName,
            mac = lockedMac,
            protocolTag = reading.protocolTag,
            rawHex = reading.rawHex
        )
    }

    private fun resetMeasurement() {
        finalFrames.clear()
        lockedAtMs = -1L
        impedanceAtMs = -1L
        stableRefKg = Double.NaN
        stableSinceMs = -1L
        phase = ScalePhase.SEARCHING
    }

    private fun medianWeight(): Double =
        if (finalFrames.isEmpty()) lastReading?.weightKg ?: 0.0 else median(finalFrames.map { it.weightKg })

    private fun median(values: List<Double>): Double {
        val sorted = values.sorted()
        val mid = sorted.size / 2
        return if (sorted.size % 2 == 1) sorted[mid] else (sorted[mid - 1] + sorted[mid]) / 2.0
    }
}
