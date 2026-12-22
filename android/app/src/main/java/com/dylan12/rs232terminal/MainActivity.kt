package com.dylan12.rs232terminal

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.Base64
import android.view.WindowManager
import android.webkit.JavascriptInterface
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.webkit.WebViewAssetLoader
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import org.json.JSONObject
import java.util.concurrent.Executors

class MainActivity : AppCompatActivity() {

    companion object {
        private const val START_URL = "https://appassets.androidplatform.net/assets/www/RS232Terminal(Style%202).html"
    }

    private lateinit var webView: WebView
    private lateinit var usbController: UsbSerialController
    private val ioExecutor = Executors.newSingleThreadExecutor()

    private var fileUploadCallback: ValueCallback<Array<Uri>>? = null
    private var pendingSaveBytes: ByteArray? = null
    private var pendingSaveFilename: String = "export.csv"

    private val requestNotificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* Foreground service still functions even if user declines notification visibility */ }

    private val openDocumentLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        val cb = fileUploadCallback
        fileUploadCallback = null
        if (uri != null) {
            cb?.onReceiveValue(arrayOf(uri))
        } else {
            cb?.onReceiveValue(null)
        }
    }

    private val createDocumentLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("*/*")
    ) { uri: Uri? ->
        val bytes = pendingSaveBytes
        pendingSaveBytes = null
        if (uri != null && bytes != null) {
            try {
                contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(bytes)
                    out.flush()
                }
                Toast.makeText(this, "已儲存: $pendingSaveFilename", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                Toast.makeText(this, "儲存失敗: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    private val polyfillScript: String by lazy {
        resources.openRawResource(R.raw.web_serial_polyfill).bufferedReader(Charsets.UTF_8).use {
            it.readText()
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Game-like immersive fullscreen (extend into display cutout + hide top status bar & bottom nav bar)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }

        webView = WebView(this).apply {
            setBackgroundColor(Color.parseColor("#0E1113"))
        }
        setContentView(webView)

        // Adjust bottom padding dynamically when soft keyboard opens so inputs are never covered in fullscreen
        ViewCompat.setOnApplyWindowInsetsListener(webView) { view, insets ->
            val imeInsets = insets.getInsets(WindowInsetsCompat.Type.ime())
            view.setPadding(0, 0, 0, imeInsets.bottom)
            insets
        }
        applyImmersiveFullscreen()

        usbController = UsbSerialController(
            context = this,
            onRxBase64Batch = { b64 ->
                evalJs("window.__androidSerialOnRx && window.__androidSerialOnRx('$b64');")
            },
            onHardwareDisconnected = {
                evalJs("window.__androidSerialOnHardwareDisconnect && window.__androidSerialOnHardwareDisconnect();")
            },
            onConnectionStateChanged = { connected ->
                if (connected) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    UsbKeepAliveService.start(this)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    UsbKeepAliveService.stop(this)
                }
            }
        )
        usbController.registerReceivers()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            requestNotificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        val assetLoader = WebViewAssetLoader.Builder()
            .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(this))
            .build()

        with(webView.settings) {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            allowFileAccess = false
            allowContentAccess = true
            builtInZoomControls = true
            displayZoomControls = false
            setSupportZoom(true)
            useWideViewPort = true
            loadWithOverviewMode = true
            cacheMode = WebSettings.LOAD_DEFAULT
            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            textZoom = 100
        }

        webView.addJavascriptInterface(AndroidSerialBridge(), "AndroidSerialBridge")

        if (WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
            WebViewCompat.addDocumentStartJavaScript(
                webView,
                polyfillScript,
                setOf("https://appassets.androidplatform.net")
            )
        }

        webView.webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(
                view: WebView,
                request: WebResourceRequest
            ): WebResourceResponse? {
                return assetLoader.shouldInterceptRequest(request.url)
            }

            override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
                super.onPageStarted(view, url, favicon)
                // Fallback for older Android System WebViews without DOCUMENT_START_SCRIPT
                view.evaluateJavascript(polyfillScript, null)
            }

            override fun shouldOverrideUrlLoading(
                view: WebView,
                request: WebResourceRequest
            ): Boolean {
                val url = request.url ?: return false
                if (url.host == "appassets.androidplatform.net") {
                    return false
                }
                return try {
                    startActivity(Intent(Intent.ACTION_VIEW, url))
                    true
                } catch (_: Exception) {
                    true
                }
            }
        }

        webView.webChromeClient = object : WebChromeClient() {
            override fun onShowFileChooser(
                view: WebView?,
                filePathCallback: ValueCallback<Array<Uri>>?,
                fileChooserParams: FileChooserParams?
            ): Boolean {
                fileUploadCallback?.onReceiveValue(null)
                fileUploadCallback = filePathCallback
                return try {
                    openDocumentLauncher.launch(arrayOf("*/*"))
                    true
                } catch (e: Exception) {
                    fileUploadCallback = null
                    false
                }
            }
        }

        // Guard Android edge-swipe Back gesture so accidental swipes don't drop live RS232 sessions or logs
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                val msg = if (usbController.isConnected()) {
                    "目前 RS232 仍在連線中！離開 App 將會中斷序列埠連線並清除未匯出的通訊記錄，確定要退出嗎？"
                } else {
                    "確定要退出 RS232 Terminal 嗎？（未匯出的通訊記錄將會清除）"
                }
                AlertDialog.Builder(this@MainActivity)
                    .setTitle("退出 RS232 Terminal？")
                    .setMessage(msg)
                    .setPositiveButton("確定退出") { _, _ ->
                        usbController.closeActivePortInternal()
                        finish()
                    }
                    .setNegativeButton("繼續使用", null)
                    .show()
            }
        })

        webView.loadUrl(START_URL)
    }

    private fun applyImmersiveFullscreen() {
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.hide(WindowInsetsCompat.Type.systemBars())
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            applyImmersiveFullscreen()
        }
    }

    override fun onStart() {
        super.onStart()
        evalJs("window.__androidSerialOnForeground && window.__androidSerialOnForeground();")
    }

    override fun onStop() {
        super.onStop()
        // Auto-stop polling & block background trigger sends when returning to Home screen
        evalJs("window.__androidSerialOnBackground && window.__androidSerialOnBackground();")
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.action == "android.hardware.usb.action.USB_DEVICE_ATTACHED") {
            Toast.makeText(this, "偵測到 USB 裝置插入，請點選 Connect 連線", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onDestroy() {
        UsbKeepAliveService.stop(this)
        usbController.closeActivePortInternal()
        usbController.unregisterReceivers()
        ioExecutor.shutdownNow()
        webView.destroy()
        super.onDestroy()
    }

    private fun evalJs(js: String) {
        runOnUiThread {
            if (!isDestroyed) {
                webView.evaluateJavascript(js, null)
            }
        }
    }

    private fun resolveRequest(reqId: Int, jsonPayload: String) {
        val quoted = JSONObject.quote(jsonPayload)
        evalJs("window.__androidSerialResolve && window.__androidSerialResolve($reqId, $quoted);")
    }

    private fun rejectRequest(reqId: Int, errName: String, errMsg: String) {
        val qName = JSONObject.quote(errName)
        val qMsg = JSONObject.quote(errMsg)
        evalJs("window.__androidSerialReject && window.__androidSerialReject($reqId, $qName, $qMsg);")
    }

    inner class AndroidSerialBridge {

        @JavascriptInterface
        fun requestPort(reqId: Int) {
            runOnUiThread {
                DriverPickerDialog.show(
                    activity = this@MainActivity,
                    controller = usbController,
                    onSelected = { choice ->
                        usbController.ensurePermission(choice.summary.device) { granted ->
                            if (!granted) {
                                rejectRequest(reqId, "NotAllowedError", "使用者拒絕了 Android USB 裝置存取權限")
                                return@ensurePermission
                            }
                            val payload = JSONObject().apply {
                                put("deviceName", choice.summary.deviceName)
                                put("vendorId", choice.summary.vendorId)
                                put("productId", choice.summary.productId)
                                put("portIndex", choice.portIndex)
                                put("driverKey", choice.driverKey)
                                put("driverLabel", choice.driverLabel)
                                put("dtr", choice.enableDtr)
                                put("rts", choice.enableRts)
                            }
                            resolveRequest(reqId, payload.toString())
                        }
                    },
                    onCancelled = {
                        rejectRequest(reqId, "NotFoundError", "No port selected by the user.")
                    }
                )
            }
        }

        @JavascriptInterface
        fun getAuthorizedPortsJson(): String {
            return usbController.getAuthorizedPortsJson()
        }

        @JavascriptInterface
        fun openPort(
            reqId: Int,
            deviceName: String,
            portIndex: Int,
            driverKey: String,
            baudRate: Int,
            dataBits: Int,
            stopBits: Int,
            parity: String,
            dtr: Boolean,
            rts: Boolean
        ) {
            ioExecutor.execute {
                try {
                    usbController.openPort(
                        deviceName = deviceName,
                        portIndex = portIndex,
                        driverKey = driverKey,
                        baudRate = baudRate,
                        dataBits = dataBits,
                        stopBits = stopBits,
                        parity = parity,
                        enableDtr = dtr,
                        enableRts = rts
                    )
                    resolveRequest(reqId, "{}")
                } catch (e: Exception) {
                    rejectRequest(reqId, "NetworkError", e.message ?: "Failed to open USB serial port")
                }
            }
        }

        @JavascriptInterface
        fun writeBase64(b64: String): String {
            return usbController.writeBase64(b64)
        }

        @JavascriptInterface
        fun setControlLines(dtrInt: Int, rtsInt: Int) {
            ioExecutor.execute {
                usbController.setControlLines(dtrInt, rtsInt)
            }
        }

        @JavascriptInterface
        fun closePort() {
            ioExecutor.execute {
                usbController.closeActivePortInternal()
            }
        }

        @JavascriptInterface
        fun saveDownloadedFile(filename: String, mimeType: String, base64Data: String) {
            runOnUiThread {
                try {
                    val bytes = Base64.decode(base64Data, Base64.DEFAULT)
                    pendingSaveBytes = bytes
                    pendingSaveFilename = filename.ifBlank { "RS232_Export.csv" }
                    createDocumentLauncher.launch(pendingSaveFilename)
                } catch (e: Exception) {
                    Toast.makeText(this@MainActivity, "匯出檔案失敗: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }
}
