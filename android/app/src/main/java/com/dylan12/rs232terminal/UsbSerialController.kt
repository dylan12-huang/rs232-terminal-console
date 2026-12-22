package com.dylan12.rs232terminal

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbDeviceConnection
import android.hardware.usb.UsbManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Base64
import com.hoho.android.usbserial.driver.CdcAcmSerialDriver
import com.hoho.android.usbserial.driver.Ch34xSerialDriver
import com.hoho.android.usbserial.driver.ChromeCcdSerialDriver
import com.hoho.android.usbserial.driver.Cp21xxSerialDriver
import com.hoho.android.usbserial.driver.FtdiSerialDriver
import com.hoho.android.usbserial.driver.GsmModemSerialDriver
import com.hoho.android.usbserial.driver.ProbeTable
import com.hoho.android.usbserial.driver.ProlificSerialDriver
import com.hoho.android.usbserial.driver.UsbSerialDriver
import com.hoho.android.usbserial.driver.UsbSerialPort
import com.hoho.android.usbserial.driver.UsbSerialProber
import com.hoho.android.usbserial.util.SerialInputOutputManager
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.IOException

data class DriverOption(
    val key: String,
    val label: String,
    val driverClass: Class<out UsbSerialDriver>?
)

data class UsbDeviceSummary(
    val device: UsbDevice,
    val deviceName: String,
    val vendorId: Int,
    val productId: Int,
    val displayTitle: String,
    val vidPidHex: String,
    val isHub: Boolean,
    val autoDetectedDriverKey: String?,
    val autoDetectedDriverLabel: String,
    val savedDriverKey: String?,
    val estimatedPortCount: Int,
    val hasPermission: Boolean
)

class UsbSerialController(
    private val context: Context,
    private val onRxBase64Batch: (String) -> Unit,
    private val onHardwareDisconnected: () -> Unit,
    private val onConnectionStateChanged: (Boolean) -> Unit
) {
    companion object {
        private const val ACTION_USB_PERMISSION = "com.dylan12.rs232terminal.USB_PERMISSION"
        private const val PREFS_NAME = "rs232_usb_driver_prefs"

        val DRIVER_OPTIONS: List<DriverOption> = listOf(
            DriverOption("auto", "自動辨識 (Auto Detect)", null),
            DriverOption("prolific", "Prolific (PL2303 / PL2303G / HXN / ATEN UC232)", ProlificSerialDriver::class.java),
            DriverOption("ftdi", "FTDI (FT232R / FT232H / FT2232 / FT4232 / FT23xX)", FtdiSerialDriver::class.java),
            DriverOption("cp210x", "Silicon Labs (CP2102 / CP2102N / CP2104 / CP2105 / CP2108)", Cp21xxSerialDriver::class.java),
            DriverOption("ch34x", "沁恆 WCH (CH340 / CH341A)", Ch34xSerialDriver::class.java),
            DriverOption("cdc", "USB CDC-ACM 標準 (CH343 / CH9102 / STM32 / ESP32 / Nordic / Arduino)", CdcAcmSerialDriver::class.java),
            DriverOption("gsm", "GSM / Cellular AT Modem", GsmModemSerialDriver::class.java),
            DriverOption("ccd", "ChromeOS CCD Debug", ChromeCcdSerialDriver::class.java)
        )

        fun driverKeyForInstance(driver: UsbSerialDriver?): String? = when (driver) {
            is ProlificSerialDriver -> "prolific"
            is FtdiSerialDriver -> "ftdi"
            is Cp21xxSerialDriver -> "cp210x"
            is Ch34xSerialDriver -> "ch34x"
            is CdcAcmSerialDriver -> "cdc"
            is GsmModemSerialDriver -> "gsm"
            is ChromeCcdSerialDriver -> "ccd"
            else -> null
        }

        fun driverLabelForKey(key: String?): String = when (key) {
            "prolific" -> "Prolific PL2303"
            "ftdi" -> "FTDI"
            "cp210x" -> "Silicon Labs CP210x"
            "ch34x" -> "WCH CH340/CH341"
            "cdc" -> "USB CDC-ACM"
            "gsm" -> "GSM Modem"
            "ccd" -> "ChromeOS CCD"
            else -> "未知晶片 (請手動指定 Driver)"
        }
    }

    private val usbManager: UsbManager = context.getSystemService(Context.USB_SERVICE) as UsbManager
    private val prefs: SharedPreferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val mainHandler = Handler(Looper.getMainLooper())

    private val extendedProber: UsbSerialProber by lazy {
        val table: ProbeTable = UsbSerialProber.getDefaultProbeTable()
        // ATEN International Co., Ltd. (VID 0x0557) UC232A / UC232A1 / UC232B / UC2322 / UC2324 (Prolific PL2303 inside)
        table.addProduct(0x0557, 0x2008, ProlificSerialDriver::class.java)
        table.addProduct(0x0557, 0x2021, ProlificSerialDriver::class.java)
        table.addProduct(0x0557, 0x2022, ProlificSerialDriver::class.java)
        UsbSerialProber(table)
    }

    private var activeDeviceName: String? = null
    private var activeConnection: UsbDeviceConnection? = null
    private var activeSerialPort: UsbSerialPort? = null
    private var activeIoManager: SerialInputOutputManager? = null

    private var pendingPermissionCallback: ((Boolean) -> Unit)? = null
    private var pendingPermissionDeviceName: String? = null

    // High-speed RX batching buffer (2ms max coalesce window or immediate flush at 4KB)
    private val rxLock = Any()
    private val rxBuffer = ByteArrayOutputStream(8192)
    private var rxFlushScheduled = false

    private val flushRxRunnable = Runnable {
        val chunk: ByteArray? = synchronized(rxLock) {
            rxFlushScheduled = false
            if (rxBuffer.size() == 0) {
                null
            } else {
                val bytes = rxBuffer.toByteArray()
                rxBuffer.reset()
                bytes
            }
        }
        if (chunk != null && chunk.isNotEmpty()) {
            val b64 = Base64.encodeToString(chunk, Base64.NO_WRAP)
            onRxBase64Batch(b64)
        }
    }

    private val permissionReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context, intent: Intent) {
            if (intent.action != ACTION_USB_PERMISSION) return
            @Suppress("DEPRECATION")
            val device: UsbDevice? = intent.getParcelableExtra(UsbManager.EXTRA_DEVICE)
            val granted = intent.getBooleanExtra(UsbManager.EXTRA_PERMISSION_GRANTED, false) ||
                (device != null && usbManager.hasPermission(device))
            val cb = pendingPermissionCallback
            pendingPermissionCallback = null
            pendingPermissionDeviceName = null
            mainHandler.post { cb?.invoke(granted) }
        }
    }

    private val detachReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context, intent: Intent) {
            if (intent.action != UsbManager.ACTION_USB_DEVICE_DETACHED) return
            @Suppress("DEPRECATION")
            val detached: UsbDevice? = intent.getParcelableExtra(UsbManager.EXTRA_DEVICE)
            if (detached != null && detached.deviceName == activeDeviceName) {
                closeActivePortInternal()
                mainHandler.post { onHardwareDisconnected() }
            }
        }
    }

    private var receiversRegistered = false

    fun registerReceivers() {
        if (receiversRegistered) return
        val permFilter = IntentFilter(ACTION_USB_PERMISSION)
        val detachFilter = IntentFilter(UsbManager.ACTION_USB_DEVICE_DETACHED)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.registerReceiver(permissionReceiver, permFilter, Context.RECEIVER_NOT_EXPORTED)
            context.registerReceiver(detachReceiver, detachFilter, Context.RECEIVER_EXPORTED)
        } else {
            context.registerReceiver(permissionReceiver, permFilter)
            context.registerReceiver(detachReceiver, detachFilter)
        }
        receiversRegistered = true
    }

    fun unregisterReceivers() {
        if (!receiversRegistered) return
        try { context.unregisterReceiver(permissionReceiver) } catch (_: Exception) {}
        try { context.unregisterReceiver(detachReceiver) } catch (_: Exception) {}
        receiversRegistered = false
    }

    fun isConnected(): Boolean = activeSerialPort != null

    fun getSavedDtr(): Boolean = prefs.getBoolean("pref_dtr", true)
    fun getSavedRts(): Boolean = prefs.getBoolean("pref_rts", true)

    fun saveControlLinePrefs(dtr: Boolean, rts: Boolean) {
        prefs.edit().putBoolean("pref_dtr", dtr).putBoolean("pref_rts", rts).apply()
    }

    private fun vidPidKey(vid: Int, pid: Int): String =
        String.format("%04X:%04X", vid, pid)

    fun getSavedDriverForDevice(vid: Int, pid: Int): String? =
        prefs.getString("driver_${vidPidKey(vid, pid)}", null)

    fun saveDriverForDevice(vid: Int, pid: Int, driverKey: String) {
        val editor = prefs.edit()
        if (driverKey == "auto") {
            editor.remove("driver_${vidPidKey(vid, pid)}")
        } else {
            editor.putString("driver_${vidPidKey(vid, pid)}", driverKey)
        }
        editor.apply()
    }

    fun scanDevices(includeHubs: Boolean = false): List<UsbDeviceSummary> {
        val results = mutableListOf<UsbDeviceSummary>()
        for (device in usbManager.deviceList.values) {
            val isHub = device.deviceClass == UsbConstants.USB_CLASS_HUB
            if (isHub && !includeHubs) continue

            val probedDriver = try {
                extendedProber.probeDevice(device)
            } catch (_: Exception) {
                null
            }
            val autoKey = driverKeyForInstance(probedDriver)
            val savedKey = getSavedDriverForDevice(device.vendorId, device.productId)
            val effectiveDriver = resolveDriver(device, savedKey ?: "auto")
            val portCount = try {
                effectiveDriver?.ports?.size?.coerceAtLeast(1) ?: 1
            } catch (_: Exception) {
                1
            }

            val mfg = try { device.manufacturerName?.trim() } catch (_: Exception) { null }
            val prod = try { device.productName?.trim() } catch (_: Exception) { null }
            val nameParts = listOfNotNull(
                mfg?.takeIf { it.isNotEmpty() },
                prod?.takeIf { it.isNotEmpty() }
            ).distinct()

            val title = when {
                nameParts.isNotEmpty() -> nameParts.joinToString(" ")
                device.vendorId == 0x0557 -> "ATEN USB-to-Serial Adapter"
                isHub -> "USB Hub Controller"
                else -> "USB Device"
            }

            val vidPidHex = String.format("VID:%04X PID:%04X", device.vendorId, device.productId)

            results.add(
                UsbDeviceSummary(
                    device = device,
                    deviceName = device.deviceName,
                    vendorId = device.vendorId,
                    productId = device.productId,
                    displayTitle = title,
                    vidPidHex = vidPidHex,
                    isHub = isHub,
                    autoDetectedDriverKey = autoKey,
                    autoDetectedDriverLabel = driverLabelForKey(autoKey),
                    savedDriverKey = savedKey,
                    estimatedPortCount = portCount,
                    hasPermission = usbManager.hasPermission(device)
                )
            )
        }
        return results.sortedWith(
            compareBy<UsbDeviceSummary> { it.isHub }
                .thenByDescending { it.autoDetectedDriverKey != null || it.savedDriverKey != null }
                .thenBy { it.deviceName }
        )
    }

    fun getAuthorizedPortsJson(): String {
        val arr = JSONArray()
        val dtr = getSavedDtr()
        val rts = getSavedRts()
        for (summary in scanDevices(includeHubs = false)) {
            if (!summary.hasPermission) continue
            val driverKey = summary.savedDriverKey ?: summary.autoDetectedDriverKey ?: continue
            for (idx in 0 until summary.estimatedPortCount) {
                val obj = JSONObject().apply {
                    put("deviceName", summary.deviceName)
                    put("vendorId", summary.vendorId)
                    put("productId", summary.productId)
                    put("portIndex", idx)
                    put("driverKey", driverKey)
                    put("driverLabel", driverLabelForKey(driverKey))
                    put("dtr", dtr)
                    put("rts", rts)
                }
                arr.put(obj)
            }
        }
        return arr.toString()
    }

    fun ensurePermission(device: UsbDevice, callback: (Boolean) -> Unit) {
        if (usbManager.hasPermission(device)) {
            callback(true)
            return
        }
        pendingPermissionCallback = callback
        pendingPermissionDeviceName = device.deviceName

        // Explicit intent + FLAG_MUTABLE required on Android 14+ (targetSdk 34) so UsbManager can populate EXTRA_PERMISSION_GRANTED
        val explicitIntent = Intent(ACTION_USB_PERMISSION).apply {
            setPackage(context.packageName)
        }
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }
        val pi = PendingIntent.getBroadcast(context, 0, explicitIntent, flags)
        usbManager.requestPermission(device, pi)
    }

    private fun instantiateDriverExplicit(driverKey: String, device: UsbDevice): UsbSerialDriver? {
        val option = DRIVER_OPTIONS.firstOrNull { it.key == driverKey }
        val cls = option?.driverClass ?: return null
        return try {
            val table = ProbeTable().apply {
                addProduct(device.vendorId, device.productId, cls)
            }
            UsbSerialProber(table).probeDevice(device)
                ?: cls.getConstructor(UsbDevice::class.java).newInstance(device)
        } catch (_: Exception) {
            null
        }
    }

    fun resolveDriver(device: UsbDevice, requestedDriverKey: String): UsbSerialDriver? {
        val key = requestedDriverKey.lowercase()
        if (key != "auto") {
            return instantiateDriverExplicit(key, device)
        }
        val saved = getSavedDriverForDevice(device.vendorId, device.productId)
        if (!saved.isNullOrBlank() && saved != "auto") {
            val fromSaved = instantiateDriverExplicit(saved, device)
            if (fromSaved != null) return fromSaved
        }
        return try {
            extendedProber.probeDevice(device)
        } catch (_: Exception) {
            null
        }
    }

    @Throws(IOException::class)
    fun openPort(
        deviceName: String,
        portIndex: Int,
        driverKey: String,
        baudRate: Int,
        dataBits: Int,
        stopBits: Int,
        parity: String,
        enableDtr: Boolean,
        enableRts: Boolean
    ) {
        closeActivePortInternal()

        val device = usbManager.deviceList[deviceName]
            ?: throw IOException("找不到指定的 USB 裝置 ($deviceName)，請確認 OTG 線材已插妥")

        if (!usbManager.hasPermission(device)) {
            throw IOException("尚未取得 Android USB 裝置存取權限")
        }

        val driver = resolveDriver(device, driverKey)
            ?: throw IOException(
                String.format(
                    "無法自動辨識此晶片 (VID:%04X PID:%04X)，請重新點選 Connect 並手動指定 Driver (例如 Prolific 或 CDC-ACM)",
                    device.vendorId,
                    device.productId
                )
            )

        val ports = driver.ports
        if (ports.isEmpty()) {
            throw IOException("此驅動未偵測到可用的 Serial Port 介面")
        }
        val targetPort = ports[portIndex.coerceIn(0, ports.size - 1)]

        val connection = usbManager.openDevice(device)
            ?: throw IOException("無法開啟 USB 裝置連線 (openDevice 回傳 null)")

        val stopBitsConst = when (stopBits) {
            2 -> UsbSerialPort.STOPBITS_2
            else -> UsbSerialPort.STOPBITS_1
        }
        val parityConst = when (parity.lowercase()) {
            "even" -> UsbSerialPort.PARITY_EVEN
            "odd" -> UsbSerialPort.PARITY_ODD
            "mark" -> UsbSerialPort.PARITY_MARK
            "space" -> UsbSerialPort.PARITY_SPACE
            else -> UsbSerialPort.PARITY_NONE
        }
        val validDataBits = when (dataBits) {
            5 -> UsbSerialPort.DATABITS_5
            6 -> UsbSerialPort.DATABITS_6
            7 -> UsbSerialPort.DATABITS_7
            else -> UsbSerialPort.DATABITS_8
        }

        try {
            targetPort.open(connection)
            targetPort.setParameters(baudRate, validDataBits, stopBitsConst, parityConst)
            try { targetPort.setDTR(enableDtr) } catch (_: Exception) {}
            try { targetPort.setRTS(enableRts) } catch (_: Exception) {}
        } catch (e: Exception) {
            try { targetPort.close() } catch (_: Exception) {}
            try { connection.close() } catch (_: Exception) {}
            throw IOException("開啟序列埠失敗 (${driver.javaClass.simpleName}): ${e.message}", e)
        }

        val ioManager = SerialInputOutputManager(targetPort, object : SerialInputOutputManager.Listener {
            override fun onNewData(data: ByteArray) {
                if (data.isEmpty()) return
                var flushImmediate = false
                synchronized(rxLock) {
                    rxBuffer.write(data)
                    if (rxBuffer.size() >= 4096) {
                        flushImmediate = true
                    } else if (!rxFlushScheduled) {
                        rxFlushScheduled = true
                        mainHandler.postDelayed(flushRxRunnable, 2L)
                    }
                }
                if (flushImmediate) {
                    mainHandler.removeCallbacks(flushRxRunnable)
                    mainHandler.post(flushRxRunnable)
                }
            }

            override fun onRunError(e: Exception) {
                // Triggered when cable is yanked or USB bus resets mid-session
                val wasActive = activeSerialPort === targetPort
                if (wasActive) {
                    closeActivePortInternal()
                    mainHandler.post { onHardwareDisconnected() }
                }
            }
        })

        activeDeviceName = device.deviceName
        activeConnection = connection
        activeSerialPort = targetPort
        activeIoManager = ioManager
        ioManager.start()

        mainHandler.post { onConnectionStateChanged(true) }
    }

    fun writeBase64(b64: String): String {
        val mgr = activeIoManager ?: return "Serial port is not open"
        return try {
            val bytes = Base64.decode(b64, Base64.DEFAULT)
            if (bytes.isNotEmpty()) {
                mgr.writeAsync(bytes)
            }
            ""
        } catch (e: Exception) {
            e.message ?: "Write error"
        }
    }

    fun setControlLines(dtrInt: Int, rtsInt: Int) {
        val port = activeSerialPort ?: return
        if (dtrInt >= 0) {
            try { port.setDTR(dtrInt == 1) } catch (_: Exception) {}
        }
        if (rtsInt >= 0) {
            try { port.setRTS(rtsInt == 1) } catch (_: Exception) {}
        }
    }

    fun closeActivePortInternal() {
        mainHandler.removeCallbacks(flushRxRunnable)
        synchronized(rxLock) {
            rxBuffer.reset()
            rxFlushScheduled = false
        }

        val mgr = activeIoManager
        activeIoManager = null
        if (mgr != null) {
            try {
                mgr.setListener(null)
                mgr.stop()
            } catch (_: Exception) {}
        }

        val port = activeSerialPort
        activeSerialPort = null
        if (port != null) {
            try { port.close() } catch (_: Exception) {}
        }

        val conn = activeConnection
        activeConnection = null
        if (conn != null) {
            try { conn.close() } catch (_: Exception) {}
        }

        activeDeviceName = null
        mainHandler.post { onConnectionStateChanged(false) }
    }
}
