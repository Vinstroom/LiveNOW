package com.celllock.app.scale

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.bluetooth.le.BluetoothLeScanner
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.os.ParcelUuid
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class BleScaleScanState(
    val isScanning: Boolean = false,
    val liveWeightKg: Double? = null,
    val liveImpedanceOhm: Double = 0.0,
    val isStabilized: Boolean = false,
    val detectedDeviceName: String? = null,
    val detectedDeviceMac: String? = null,
    val protocolTag: String? = null,
    val lastRawHex: String? = null,
    val phase: ScalePhase = ScalePhase.SEARCHING,
    val statusMessage: String = "Tocá Escanear y subite descalzo a tu balanza OKOK.",
    val errorMessage: String? = null
)

class OkokBleScanner(private val context: Context) {
    private val appContext = context.applicationContext

    private val _state = MutableStateFlow(BleScaleScanState())
    val state: StateFlow<BleScaleScanState> = _state.asStateFlow()

    private var scanner: BluetoothLeScanner? = null
    private var activeCallback: ScanCallback? = null
    private var onFinalReadingCallback: ((ParsedScaleReading, String?, String?) -> Unit)? = null

    private var session: ScaleMeasurementSession? = null
    private var scanStartedAtMs = 0L
    private val mainHandler = Handler(Looper.getMainLooper())
    private val ticker = object : Runnable {
        override fun run() {
            val current = session ?: return
            val now = SystemClock.elapsedRealtime()
            if (current.lastFrameAtMs < 0 && now - scanStartedAtMs >= NO_SCALE_TIMEOUT_MS) {
                stopScan()
                _state.value = _state.value.copy(
                    statusMessage = "No detecté la balanza. Subite descalzo para encenderla y tocá Escanear de nuevo."
                )
                return
            }
            current.onTick(now)?.let { handleEvent(it) }
            if (session != null) mainHandler.postDelayed(this, TICK_MS)
        }
    }

    fun hasBluetoothPermissions(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.BLUETOOTH_SCAN
            ) == PackageManager.PERMISSION_GRANTED &&
                ContextCompat.checkSelfPermission(
                    appContext,
                    Manifest.permission.BLUETOOTH_CONNECT
                ) == PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
        }
    }

    /**
     * Starts listening for the scale. The reading is delivered once, only after the scale locked
     * the weight AND finished its impedance measurement (or gave up on it), never mid-measurement.
     * [pairedMac] makes the scanner prefer the scale used before when several are around.
     */
    @SuppressLint("MissingPermission")
    fun startScan(
        pairedMac: String? = null,
        onFinalReading: (ParsedScaleReading, deviceName: String?, mac: String?) -> Unit
    ) {
        if (!hasBluetoothPermissions()) {
            _state.value = BleScaleScanState(
                isScanning = false,
                errorMessage = "Faltan permisos de Bluetooth para detectar tu balanza."
            )
            return
        }

        val btManager = appContext.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        val adapter = btManager?.adapter
        if (adapter == null || !adapter.isEnabled) {
            _state.value = BleScaleScanState(
                isScanning = false,
                errorMessage = "Activá el Bluetooth del celular antes de escanear."
            )
            return
        }

        stopScan()

        val bleScanner = adapter.bluetoothLeScanner
        if (bleScanner == null) {
            _state.value = BleScaleScanState(
                isScanning = false,
                errorMessage = "Tu dispositivo no soporta escaneo BLE en este momento."
            )
            return
        }

        val callback = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                handleScanResult(result)
            }

            override fun onBatchScanResults(results: MutableList<ScanResult>) {
                results.forEach { handleScanResult(it) }
            }

            override fun onScanFailed(errorCode: Int) {
                stopScan()
                _state.value = _state.value.copy(
                    isScanning = false,
                    errorMessage = "Error al iniciar escaneo BLE (código $errorCode)."
                )
            }
        }

        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()

        runCatching {
            bleScanner.startScan(null, settings, callback)
            scanner = bleScanner
            activeCallback = callback
            onFinalReadingCallback = onFinalReading
            session = ScaleMeasurementSession(pairedMac = pairedMac?.takeIf { it.isNotBlank() })
            scanStartedAtMs = SystemClock.elapsedRealtime()
            mainHandler.postDelayed(ticker, TICK_MS)
            _state.value = BleScaleScanState(
                isScanning = true,
                statusMessage = "Buscando balanza OKOK... subite descalzo."
            )
        }.onFailure { err ->
            _state.value = BleScaleScanState(
                isScanning = false,
                errorMessage = "No se pudo iniciar Bluetooth: ${err.localizedMessage ?: "error desconocido"}"
            )
        }
    }

    @SuppressLint("MissingPermission")
    fun stopScan() {
        val cb = activeCallback
        val sc = scanner
        activeCallback = null
        scanner = null
        onFinalReadingCallback = null
        session = null
        mainHandler.removeCallbacks(ticker)
        if (cb != null && sc != null) {
            runCatching { sc.stopScan(cb) }
        }
        _state.value = _state.value.copy(isScanning = false)
    }

    @SuppressLint("MissingPermission")
    private fun handleScanResult(result: ScanResult) {
        val current = session ?: return
        val record = result.scanRecord ?: return
        val deviceName = runCatching { result.device?.name }.getOrNull() ?: record.deviceName
        val mac = runCatching { result.device?.address }.getOrNull()

        var parsed: ParsedScaleReading? = null

        // 1) Manufacturer Specific Data (OKOK / Chipsea broadcast)
        val mfg = record.manufacturerSpecificData
        if (mfg != null) {
            for (i in 0 until mfg.size()) {
                val bytes = mfg.valueAt(i) ?: continue
                val candidate = OkokBleParser.parseManufacturerData(mfg.keyAt(i), bytes, mac)
                if (candidate != null) {
                    parsed = candidate
                    break
                }
            }
        }

        // 2) Fallback: Standard Bluetooth SIG Body Composition (0x181B)
        if (parsed == null) {
            record.getServiceData(BODY_COMPOSITION_UUID)?.let {
                parsed = OkokBleParser.parseServiceData(0x181B, it)
            }
        }

        val reading = parsed
        if (reading == null) {
            if (current.phase == ScalePhase.SEARCHING && OkokBleParser.isLikelyScaleName(deviceName)) {
                _state.value = _state.value.copy(
                    detectedDeviceName = deviceName,
                    detectedDeviceMac = mac,
                    statusMessage = "Balanza detectada ($deviceName). Subite y quedate quieto..."
                )
            }
            return
        }

        val event = current.onFrame(reading, mac, deviceName, SystemClock.elapsedRealtime()) ?: return
        Log.d(TAG, "${reading.protocolTag} $mac final=${reading.isStabilized} ${reading.weightKg}kg ${reading.impedanceOhm}ohm [${reading.rawHex}] -> ${current.phase}")
        handleEvent(event)
    }

    private fun handleEvent(event: ScaleSessionEvent) {
        when (event) {
            is ScaleSessionEvent.Progress -> {
                val kg = String.format(java.util.Locale.US, "%.1f", event.weightKg)
                _state.value = _state.value.copy(
                    isScanning = true,
                    liveWeightKg = event.weightKg,
                    liveImpedanceOhm = event.impedanceOhm,
                    isStabilized = event.phase == ScalePhase.LOCKED || event.phase == ScalePhase.IMPEDANCE,
                    phase = event.phase,
                    detectedDeviceName = event.deviceName ?: "Balanza OKOK",
                    detectedDeviceMac = event.mac,
                    protocolTag = event.protocolTag,
                    lastRawHex = event.rawHex,
                    statusMessage = when (event.phase) {
                        ScalePhase.LOCKED ->
                            "Peso estable: $kg kg. Midiendo composición, no te bajes... (${event.secondsLeft ?: 0}s)"
                        ScalePhase.IMPEDANCE -> "Composición medida. Terminando, no te bajes..."
                        else -> "Pesando... quedate quieto y descalzo."
                    },
                    errorMessage = null
                )
            }
            is ScaleSessionEvent.Final -> {
                val r = event.reading
                val kg = String.format(java.util.Locale.US, "%.1f", r.weightKg)
                Log.d(TAG, "FINAL ${r.protocolTag} ${event.mac} ${r.weightKg}kg ${r.impedanceOhm}ohm frames=${event.framesUsed}")
                val listener = onFinalReadingCallback
                stopScan()
                _state.value = _state.value.copy(
                    isScanning = false,
                    liveWeightKg = r.weightKg,
                    liveImpedanceOhm = r.impedanceOhm,
                    isStabilized = true,
                    phase = ScalePhase.DONE,
                    detectedDeviceName = event.deviceName ?: "Balanza OKOK",
                    detectedDeviceMac = event.mac,
                    protocolTag = r.protocolTag,
                    lastRawHex = r.rawHex,
                    statusMessage = if (r.impedanceOhm > 0.0) {
                        "Pesaje registrado: $kg kg · ${r.impedanceOhm.toInt()} Ω"
                    } else {
                        "Pesaje registrado: $kg kg (sin composición: subite descalzo y esperá a que termine)"
                    },
                    errorMessage = null
                )
                listener?.invoke(r, event.deviceName ?: "Balanza OKOK", event.mac)
            }
        }
    }

    private companion object {
        const val TAG = "OkokScale"
        const val TICK_MS = 500L
        const val NO_SCALE_TIMEOUT_MS = 90_000L
        val BODY_COMPOSITION_UUID: ParcelUuid = ParcelUuid.fromString("0000181b-0000-1000-8000-00805f9b34fb")
    }
}
