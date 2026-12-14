package com.ademesma.powershade.core.system

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationManager
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.location.LocationManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.TrafficStats
import android.net.wifi.WifiManager
import android.nfc.NfcAdapter
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.ademesma.powershade.core.util.ScreenUtils
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

/**
 * One place that knows how to *read* and (where Android permits it) *toggle* the
 * system state shown by the quick settings tiles and the custom status bar.
 *
 * Design notes
 *  - State is exposed as [StateFlow]s so Compose UIs simply collect.
 *  - A single [BroadcastReceiver] listens for the relevant system broadcasts and
 *    pushes fresh snapshots (`refreshAll`). This avoids each tile registering its
 *    own receiver, which on older Android versions has a real cost.
 *  - Every manufacturer-specific setting write is wrapped in [runCatching]: on
 *    many devices the corresponding global/system setting can only be written by
 *    system apps. In those cases we report `false` and the UI opens the relevant
 *    Settings screen instead (handled by the tile layer).
 */
class SystemRepository private constructor(private val context: Context) {

    private val handler = Handler(Looper.getMainLooper())
    private val receiverRegistered = AtomicBoolean(false)

    // ---------------------------------------------------------------- state
    private val _wifiEnabled = MutableStateFlow(false)
    val wifiEnabled: StateFlow<Boolean> = _wifiEnabled.asStateFlow()

    private val _wifiSsid = MutableStateFlow<String?>(null)
    val wifiSsid: StateFlow<String?> = _wifiSsid.asStateFlow()

    private val _wifiSignal = MutableStateFlow(0)
    val wifiSignal: StateFlow<Int> = _wifiSignal.asStateFlow()

    private val _bluetoothEnabled = MutableStateFlow(false)
    val bluetoothEnabled: StateFlow<Boolean> = _bluetoothEnabled.asStateFlow()

    private val _bluetoothConnected = MutableStateFlow(false)
    val bluetoothConnected: StateFlow<Boolean> = _bluetoothConnected.asStateFlow()

    private val _mobileDataEnabled = MutableStateFlow(false)
    val mobileDataEnabled: StateFlow<Boolean> = _mobileDataEnabled.asStateFlow()

    private val _airplaneMode = MutableStateFlow(false)
    val airplaneMode: StateFlow<Boolean> = _airplaneMode.asStateFlow()

    private val _dndEnabled = MutableStateFlow(false)
    val dndEnabled: StateFlow<Boolean> = _dndEnabled.asStateFlow()

    private val _autoRotate = MutableStateFlow(false)
    val autoRotate: StateFlow<Boolean> = _autoRotate.asStateFlow()

    private val _batterySaver = MutableStateFlow(false)
    val batterySaver: StateFlow<Boolean> = _batterySaver.asStateFlow()

    private val _locationEnabled = MutableStateFlow(false)
    val locationEnabled: StateFlow<Boolean> = _locationEnabled.asStateFlow()

    private val _flashlight = MutableStateFlow(false)
    val flashlight: StateFlow<Boolean> = _flashlight.asStateFlow()

    private val _nfcEnabled = MutableStateFlow(false)
    val nfcEnabled: StateFlow<Boolean> = _nfcEnabled.asStateFlow()

    private val _hotspotEnabled = MutableStateFlow(false)
    val hotspotEnabled: StateFlow<Boolean> = _hotspotEnabled.asStateFlow()

    private val _batteryLevel = MutableStateFlow(100)
    val batteryLevel: StateFlow<Int> = _batteryLevel.asStateFlow()

    private val _batteryCharging = MutableStateFlow(false)
    val batteryCharging: StateFlow<Boolean> = _batteryCharging.asStateFlow()

    private val _thermalStatus = MutableStateFlow(0)
    val thermalStatus: StateFlow<Int> = _thermalStatus.asStateFlow()

    private val _cellularSignal = MutableStateFlow(0)
    val cellularSignal: StateFlow<Int> = _cellularSignal.asStateFlow()

    private val _networkSpeed = MutableStateFlow(0L)
    val networkSpeed: StateFlow<Long> = _networkSpeed.asStateFlow()

    private val _nightMode = MutableStateFlow(false)
    val nightMode: StateFlow<Boolean> = _nightMode.asStateFlow()

    private val _carrierName = MutableStateFlow("")
    val carrierName: StateFlow<String> = _carrierName.asStateFlow()

    // ------------------------------------------------------------- managers
    private val wifiManager: WifiManager? =
        context.applicationContext.getSystemService(WifiManager::class.java)

    private val bluetoothAdapter: BluetoothAdapter? by lazy {
        context.getSystemService(BluetoothManager::class.java)?.adapter
    }

    private val notificationManager: NotificationManager? =
        context.getSystemService(NotificationManager::class.java)

    private val locationManager: LocationManager? =
        context.getSystemService(LocationManager::class.java)

    private val powerManager: PowerManager? = context.getSystemService(PowerManager::class.java)

    private val nfcAdapter: NfcAdapter? = runCatching { NfcAdapter.getDefaultAdapter(context) }.getOrNull()

    private val connectivityManager: ConnectivityManager? =
        context.getSystemService(ConnectivityManager::class.java)

    private val cameraManager: CameraManager? = context.getSystemService(CameraManager::class.java)

    // ------------------------------------------------------------ receiver
    private val systemReceiver = object : BroadcastReceiver() {
        override fun onReceive(receiverContext: Context?, intent: Intent?) {
            refreshAll()
        }
    }

    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(receiverContext: Context?, intent: Intent?) {
            intent?.let { readBattery(it) }
        }
    }

    fun start() {
        if (!receiverRegistered.compareAndSet(false, true)) return
        val filter = IntentFilter().apply {
            addAction(WifiManager.WIFI_STATE_CHANGED_ACTION)
            addAction(WifiManager.RSSI_CHANGED_ACTION)
            addAction(WifiManager.NETWORK_STATE_CHANGED_ACTION)
            addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
            addAction(BluetoothAdapter.ACTION_CONNECTION_STATE_CHANGED)
            addAction(Intent.ACTION_AIRPLANE_MODE_CHANGED)
            addAction(NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED)
            addAction(Intent.ACTION_LOCALE_CHANGED)
            addAction(Intent.ACTION_CONFIGURATION_CHANGED)
            addAction(ConnectivityManager.CONNECTIVITY_ACTION)
            addAction(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
            addAction("android.nfc.action.ADAPTER_STATE_CHANGED")
            addAction(Intent.ACTION_SCREEN_ON)
        }
        ContextCompat.registerReceiver(
            context, systemReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED
        )
        ContextCompat.registerReceiver(
            context,
            batteryReceiver,
            IntentFilter(Intent.ACTION_BATTERY_CHANGED),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        readBattery(context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)))
        refreshAll()
        scheduleTicker()
    }

    fun stop() {
        if (!receiverRegistered.compareAndSet(true, false)) return
        runCatching { context.unregisterReceiver(systemReceiver) }
        runCatching { context.unregisterReceiver(batteryReceiver) }
        handler.removeCallbacksAndMessages(null)
    }

    /** Rotating values (network speed, signal, hotspot polling) tick slowly. */
    private fun scheduleTicker() {
        if (!receiverRegistered.get()) return
        handler.postDelayed(tickerRunnable, TICK_MS)
    }

    private val tickerRunnable = object : Runnable {
        override fun run() {
            if (!receiverRegistered.get()) return
            updateNetworkSpeed()
            updateCellularSignal()
            updateHotspot()
            handler.postDelayed(this, TICK_MS)
        }
    }

    fun refreshAll() {
        _wifiEnabled.value = wifiManager?.isWifiEnabled == true
        updateWifiDetails()
        _bluetoothEnabled.value = readBluetoothEnabled()
        _bluetoothConnected.value = readBluetoothConnected()
        _mobileDataEnabled.value = readMobileData()
        _airplaneMode.value = readAirplane()
        _dndEnabled.value = readDnd()
        _autoRotate.value = readAutoRotate()
        _batterySaver.value = powerManager?.isPowerSaveMode == true
        _locationEnabled.value = readLocation()
        _nfcEnabled.value = nfcAdapter?.isEnabled == true
        _nightMode.value = readNightMode()
        _carrierName.value = readCarrier()
        _cellularSignal.value = updateCellularSignal()
        updateHotspot()
    }

    // =============================================================== toggles

    /** @return true when the change was actually applied. */
    fun setWifi(enabled: Boolean): Boolean = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && !isWifiToggleAllowed()) {
            false
        } else {
            @Suppress("DEPRECATION")
            val applied = wifiManager?.setWifiEnabled(enabled) == true
            if (applied) _wifiEnabled.value = enabled
            applied || wifiManager?.isWifiEnabled == enabled
        }
    }.getOrDefault(false)

    fun setBluetooth(enabled: Boolean): Boolean {
        val adapter = bluetoothAdapter ?: return false
        // BluetoothAdapter#enable/disable is a no-op for non-system apps since Android 13.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) return false
        return runCatching {
            @Suppress("DEPRECATION")
            if (enabled) adapter.enable() else adapter.disable()
            true
        }.getOrDefault(false)
    }

    fun toggleAirplane(): Boolean = writeGlobalInt(
        Settings.Global.AIRPLANE_MODE_ON, if (readAirplane()) 0 else 1
    ) && broadcastAirplane(!readAirplane())

    private fun broadcastAirplane(enabled: Boolean): Boolean = runCatching {
        context.sendBroadcast(Intent(Intent.ACTION_AIRPLANE_MODE_CHANGED).apply {
            putExtra("state", enabled)
        })
        _airplaneMode.value = enabled
        true
    }.getOrDefault(false)

    fun setDnd(enabled: Boolean): Boolean {
        val manager = notificationManager ?: return false
        if (!manager.isNotificationPolicyAccessGranted) return false
        return runCatching {
            manager.setInterruptionFilter(
                if (enabled) NotificationManager.INTERRUPTION_FILTER_PRIORITY
                else NotificationManager.INTERRUPTION_FILTER_ALL
            )
            _dndEnabled.value = enabled
            true
        }.getOrDefault(false)
    }

    fun setAutoRotate(enabled: Boolean): Boolean = writeSystemInt(
        Settings.System.ACCELEROMETER_ROTATION, if (enabled) 1 else 0
    ).also { if (it) _autoRotate.value = enabled }

    fun setBatterySaver(enabled: Boolean): Boolean {
        if (Settings.System.canWrite(context)) {
            val ok = writeGlobalInt("low_power", if (enabled) 1 else 0)
            if (ok) {
                _batterySaver.value = enabled
                return true
            }
        }
        // Without WRITE_SETTINGS we cannot flip it; ask the system to handle the change.
        val intent = Intent("android.settings.BATTERY_SAVER_SETTINGS")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching {
            context.startActivity(intent)
            false
        }.getOrDefault(false)
    }

    fun setMobileData(enabled: Boolean): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            @Suppress("DEPRECATION")
            val ok = runCatching {
                val tm = context.getSystemService(android.telephony.TelephonyManager::class.java)
                val method = tm.javaClass.getMethod(
                    "setDataEnabled", Boolean::class.javaPrimitiveType!!
                )
                method.invoke(tm, enabled)
                true
            }.getOrDefault(false)
            if (ok) _mobileDataEnabled.value = enabled
            return ok
        }
        // Reflective TelephonyManager#setDataEnabled is blocked from API 28 onwards.
        return false
    }

    fun setNfc(enabled: Boolean): Boolean {
        // NFC cannot be toggled by third-party apps; the tile opens Settings instead.
        return false
    }

    fun setFlashlight(enabled: Boolean): Boolean {
        val manager = cameraManager ?: return false
        return runCatching {
            val cameraId = manager.cameraIdList.firstOrNull { id ->
                manager.getCameraCharacteristics(id)
                    .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            } ?: return false
            manager.setTorchMode(cameraId, enabled)
            _flashlight.value = enabled
            true
        }.getOrDefault(false)
    }

    fun isFlashlightAvailable(): Boolean = runCatching {
        val manager = cameraManager ?: return false
        manager.cameraIdList.any { id ->
            manager.getCameraCharacteristics(id)
                .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        }
    }.getOrDefault(false)

    fun isFlashlightOn(): Boolean = _flashlight.value

    /** Reads the "hotspot enabled" system setting where the device exposes it. */
    private fun updateHotspot() {
        _hotspotEnabled.value = runCatching {
            val tethering = Settings.Global.getInt(
                context.contentResolver, "soft_ap_enabled", 0
            )
            tethering == 1
        }.getOrDefault(false)
    }

    // ================================================================= reads
    private fun readAirplane(): Boolean = runCatching {
        Settings.Global.getInt(context.contentResolver, Settings.Global.AIRPLANE_MODE_ON) == 1
    }.getOrDefault(false)

    private fun readDnd(): Boolean = runCatching {
        notificationManager?.currentInterruptionFilter?.let {
            it != NotificationManager.INTERRUPTION_FILTER_ALL
        } == true
    }.getOrDefault(false)

    private fun readAutoRotate(): Boolean = runCatching {
        Settings.System.getInt(context.contentResolver, Settings.System.ACCELEROMETER_ROTATION) == 1
    }.getOrDefault(false)

    private fun readLocation(): Boolean = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            locationManager?.isLocationEnabled == true
        } else {
            @Suppress("DEPRECATION")
            locationManager?.isProviderEnabled(LocationManager.GPS_PROVIDER) == true ||
                locationManager?.isProviderEnabled(LocationManager.NETWORK_PROVIDER) == true
        }
    }.getOrDefault(false)

    private fun readNightMode(): Boolean = runCatching {
        (context.resources.configuration.uiMode and
            android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
            android.content.res.Configuration.UI_MODE_NIGHT_YES
    }.getOrDefault(false)

    @SuppressLint("MissingPermission")
    private fun readBluetoothEnabled(): Boolean = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            // We can still read the setting without BLUETOOTH_CONNECT.
            Settings.Global.getInt(context.contentResolver, Settings.Global.BLUETOOTH_ON) != 0
        } else {
            bluetoothAdapter?.isEnabled == true
        }
    }.getOrDefault(false)

    @SuppressLint("MissingPermission")
    private fun readBluetoothConnected(): Boolean = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) !=
            PackageManager.PERMISSION_GRANTED
        ) return false
        val adapter = bluetoothAdapter ?: return false
        adapter.getProfileConnectionState(android.bluetooth.BluetoothProfile.HEADSET) ==
            android.bluetooth.BluetoothProfile.STATE_CONNECTED ||
            adapter.getProfileConnectionState(android.bluetooth.BluetoothProfile.A2DP) ==
            android.bluetooth.BluetoothProfile.STATE_CONNECTED
    }.getOrDefault(false)

    @SuppressLint("MissingPermission")
    private fun readMobileData(): Boolean = runCatching {
        @Suppress("DEPRECATION")
        val tm = context.getSystemService(android.telephony.TelephonyManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching { tm?.isDataEnabled }.getOrDefault(false)
        } else {
            runCatching {
                @Suppress("DEPRECATION")
                tm?.dataState == android.telephony.TelephonyManager.DATA_CONNECTED
            }.getOrDefault(false)
        }
    }.getOrDefault(false)

    @SuppressLint("MissingPermission")
    private fun readCarrier(): String = runCatching {
        val tm = context.getSystemService(android.telephony.TelephonyManager::class.java) ?: return ""
        @Suppress("DEPRECATION")
        tm.networkOperatorName?.takeIf { it.isNotBlank() } ?: ""
    }.getOrDefault("")

    private fun updateWifiDetails() {
        runCatching {
            @Suppress("DEPRECATION")
            val info = wifiManager?.connectionInfo ?: return
            @Suppress("DEPRECATION")
            val ssid = info.ssid?.replace("\"", "")
            _wifiSsid.value = ssid?.takeIf { it != "<unknown ssid>" }
            _wifiSignal.value = WifiManager.calculateSignalLevel(info.rssi, 5)
        }
    }

    /** Wi-Fi toggling is restricted to system apps / privileged installs since Android 10. */
    private fun isWifiToggleAllowed(): Boolean = runCatching {
        // On Q+ the API call reports false but that only means "requires privileged".
        // Realistically a non-system app can never apply it; treat as unsupported.
        false
    }.getOrDefault(false)

    private fun updateCellularSignal(): Int = runCatching {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_PHONE_STATE) !=
            PackageManager.PERMISSION_GRANTED
        ) return 0
        @Suppress("DEPRECATION")
        val tm = context.getSystemService(android.telephony.TelephonyManager::class.java) ?: return 0
        @Suppress("DEPRECATION")
        val level = when (tm.networkType) {
            android.telephony.TelephonyManager.NETWORK_TYPE_NR -> 5
            android.telephony.TelephonyManager.NETWORK_TYPE_LTE -> 4
            android.telephony.TelephonyManager.NETWORK_TYPE_HSPAP,
            android.telephony.TelephonyManager.NETWORK_TYPE_HSPA,
            android.telephony.TelephonyManager.NETWORK_TYPE_HSDPA,
            android.telephony.TelephonyManager.NETWORK_TYPE_HSUPA,
            android.telephony.TelephonyManager.NETWORK_TYPE_UMTS -> 3
            android.telephony.TelephonyManager.NETWORK_TYPE_EDGE,
            android.telephony.TelephonyManager.NETWORK_TYPE_GPRS -> 2
            android.telephony.TelephonyManager.NETWORK_TYPE_UNKNOWN -> 0
            else -> 2
        }
        _cellularSignal.value = level
        level
    }.getOrDefault(0)

    private fun updateNetworkSpeed() {
        val rx = TrafficStats.getTotalRxBytes()
        val tx = TrafficStats.getTotalTxBytes()
        if (rx < 0 || tx < 0) return
        val now = System.currentTimeMillis()
        val lastRx = lastRxBytes
        val lastTx = lastTxBytes
        val lastAt = lastSampleAt
        lastRxBytes = rx
        lastTxBytes = tx
        lastSampleAt = now
        if (lastAt == 0L || lastRx == 0L) return
        val elapsed = (now - lastAt).coerceAtLeast(1)
        val delta = (rx - lastRx).coerceAtLeast(0) + (tx - lastTx).coerceAtLeast(0)
        _networkSpeed.value = delta * 1000 / elapsed
    }

    private var lastRxBytes = 0L
    private var lastTxBytes = 0L
    private var lastSampleAt = 0L

    private fun readBattery(intent: Intent?) {
        if (intent == null) return
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        if (level >= 0 && scale > 0) {
            _batteryLevel.value = (level * 100f / scale).toInt().coerceIn(0, 100)
        }
        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        _batteryCharging.value = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            _thermalStatus.value = powerManager?.currentThermalStatus ?: 0
        }
    }

    // ============================================================ utilities
    private fun writeGlobalInt(key: String, value: Int): Boolean = runCatching {
        Settings.Global.putInt(context.contentResolver, key, value)
    }.getOrDefault(false)

    private fun writeSystemInt(key: String, value: Int): Boolean = runCatching {
        Settings.System.putInt(context.contentResolver, key, value)
    }.getOrDefault(false)

    fun isNetworkConnected(): Boolean {
        val caps = connectivityManager?.getNetworkCapabilities(
            connectivityManager.activeNetwork
        ) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    fun isOnWifi(): Boolean {
        val caps = connectivityManager?.getNetworkCapabilities(
            connectivityManager.activeNetwork
        ) ?: return false
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
    }

    /**
     * Reads system uptime-independent storage usage for the overview card.
     * Returns used/total bytes.
     */
    fun storageUsage(): Pair<Long, Long> {
        val stat = android.os.StatFs(File(context.filesDir.absolutePath).absolutePath)
        val total = stat.blockCountLong * stat.blockSizeLong
        val free = stat.availableBlocksLong * stat.blockSizeLong
        return (total - free) to total
    }

    fun freeRamGb(): Float {
        val activityManager = context.getSystemService(android.app.ActivityManager::class.java)
        val info = android.app.ActivityManager.MemoryInfo()
        activityManager?.getMemoryInfo(info)
        return (info.availMem / 1_073_741_824.0).toFloat()
    }

    fun screenDensity(): Int = context.resources.displayMetrics.densityDpi

    fun isNightMode(): Boolean = _nightMode.value

    fun isAirplaneOn(): Boolean = _airplaneMode.value

    fun isScreenOn(): Boolean = runCatching {
        powerManager?.isInteractive == true
    }.getOrDefault(true)

    fun isWifiSupported(): Boolean = context.packageManager.hasSystemFeature(
        PackageManager.FEATURE_WIFI
    )

    fun isBluetoothSupported(): Boolean = bluetoothAdapter != null

    fun isNfcSupported(): Boolean = nfcAdapter != null

    fun screenSizePx(): android.graphics.Point = ScreenUtils.screenSize(context)

    companion object {
        private const val TICK_MS = 2_000L

        @Volatile
        private var instanceRef: SystemRepository? = null

        fun get(context: Context): SystemRepository =
            instanceRef ?: synchronized(this) {
                instanceRef ?: SystemRepository(context.applicationContext).also { instanceRef = it }
            }
    }
}
