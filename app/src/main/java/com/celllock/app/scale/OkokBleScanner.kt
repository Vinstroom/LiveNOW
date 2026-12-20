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
import android.os.ParcelUuid
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.abs

data class BleScaleScanState(
    val isScanning: Boolean = false,
    val liveWeightKg: Double? = null,
    val liveImpedanceOhm: Double = 0.0,
    val isStabilized: Boolean = false,
    val detectedDeviceName: String? = null,
    val detectedDeviceMac: String? = null,
    val protocolTag: String? = null,
    val lastRawHex: String? = null,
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

    private var consecutiveMatchCount = 0
    private var lastCandidateWeight = 0.0
    private var hasDeliveredFinalReading = false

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

    @SuppressLint("MissingPermission")
    fun startScan(onFinalReading: (ParsedScaleReading, deviceName: String?, mac: String?) -> Unit) {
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

        onFinalReadingCallback = onFinalReading
        consecutiveMatchCount = 0
        lastCandidateWeight = 0.0
        hasDeliveredFinalReading = false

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
        if (cb != null && sc != null) {
            runCatching { sc.stopScan(cb) }
        }
        _state.value = _state.value.copy(isScanning = false)
    }

    @SuppressLint("MissingPermission")
    private fun handleScanResult(result: ScanResult) {
        if (hasDeliveredFinalReading) return
        val record = result.scanRecord ?: return
        val deviceName = runCatching { result.device?.name }.getOrNull() ?: record.deviceName
        val mac = runCatching { result.device?.address }.getOrNull()

        var parsed: ParsedScaleReading? = null

        // 1) Try Manufacturer Specific Data (OKOK / Chipsea broadcast)
        val mfg = record.manufacturerSpecificData
        if (mfg != null) {
            for (i in 0 until mfg.size()) {
                val companyId = mfg.keyAt(i)
                val bytes = mfg.valueAt(i) ?: continue
                val candidate = OkokBleParser.parseManufacturerData(companyId, bytes)
                if (candidate != null) {
                    parsed = candidate
                    break
                }
            }
        }

        // 2) Fallback: Standard Bluetooth SIG Body Composition (0x181B)
        if (parsed == null) {
            val uuid181b = ParcelUuid.fromString("0000181b-0000-1000-8000-00805f9b34fb")
            val svcBytes = record.getServiceData(uuid181b)
            if (svcBytes != null) {
                parsed = OkokBleParser.parseServiceData(0x181B, svcBytes)
            }
        }

        // If device name looks like OKOK/Chipsea even before stable packet, show detection status
        if (parsed == null) {
            if (OkokBleParser.isLikelyScaleName(deviceName)) {
                _state.value = _state.value.copy(
                    detectedDeviceName = deviceName,
                    detectedDeviceMac = mac,
                    statusMessage = "Balanza detectada ($deviceName). Quedate quieto..."
                )
            }
            return
        }

        if (abs(parsed.weightKg - lastCandidateWeight) <= 0.05) {
            consecutiveMatchCount += 1
        } else {
            lastCandidateWeight = parsed.weightKg
            consecutiveMatchCount = 1
        }

        val stabilizedNow = parsed.isStabilized || consecutiveMatchCount >= 4

        _state.value = _state.value.copy(
            isScanning = !stabilizedNow,
            liveWeightKg = parsed.weightKg,
            liveImpedanceOhm = parsed.impedanceOhm,
            isStabilized = stabilizedNow,
            detectedDeviceName = deviceName ?: "Balanza OKOK",
            detectedDeviceMac = mac,
            protocolTag = parsed.protocolTag,
            lastRawHex = parsed.rawHex,
            statusMessage = if (stabilizedNow) {
                "Pesaje registrado (${parsed.weightKg} kg)"
            } else {
                "Midiendo... mantenete quieto en la balanza"
            },
            errorMessage = null
        )

        if (stabilizedNow) {
            hasDeliveredFinalReading = true
            val listener = onFinalReadingCallback
            stopScan()
            listener?.invoke(parsed, deviceName ?: "Balanza OKOK", mac)
        }
    }
}
