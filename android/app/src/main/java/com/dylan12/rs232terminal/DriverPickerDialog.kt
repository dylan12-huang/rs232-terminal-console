package com.dylan12.rs232terminal

import android.app.Activity
import android.app.AlertDialog
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView

data class SelectedPortChoice(
    val summary: UsbDeviceSummary,
    val driverKey: String,
    val driverLabel: String,
    val portIndex: Int,
    val enableDtr: Boolean,
    val enableRts: Boolean
)

object DriverPickerDialog {

    fun show(
        activity: Activity,
        controller: UsbSerialController,
        onSelected: (SelectedPortChoice) -> Unit,
        onCancelled: () -> Unit
    ) {
        val density = activity.resources.displayMetrics.density
        fun dp(v: Int): Int = (v * density + 0.5f).toInt()

        val bg0 = Color.parseColor("#14181B")
        val bg2 = Color.parseColor("#1B2024")
        val bg3 = Color.parseColor("#232A2F")
        val border = Color.parseColor("#333D44")
        val amber = Color.parseColor("#EAA23C")
        val cyan = Color.parseColor("#6FB3CF")
        val red = Color.parseColor("#E05A4E")
        val txt0 = Color.parseColor("#DBE1E5")
        val txt1 = Color.parseColor("#93A1AA")

        fun cardBackground(strokeColor: Int = border, fillColor: Int = bg2): GradientDrawable =
            GradientDrawable().apply {
                setColor(fillColor)
                setStroke(dp(1), strokeColor)
                cornerRadius = dp(4).toFloat()
            }

        val rootScroll = ScrollView(activity).apply {
            setBackgroundColor(bg0)
        }

        val container = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(16), dp(18), dp(14))
        }
        rootScroll.addView(container)

        // Header Row (Title + Rescan button)
        val headerRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val titleView = TextView(activity).apply {
            text = "USB SERIAL 裝置與驅動選擇"
            setTextColor(amber)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val rescanBtn = Button(activity).apply {
            text = "重新掃描"
            isAllCaps = false
            setTextColor(txt0)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            background = cardBackground(amber, bg3)
            setPadding(dp(12), dp(6), dp(12), dp(6))
            minimumHeight = 0
            minHeight = 0
        }
        headerRow.addView(titleView)
        headerRow.addView(rescanBtn)
        container.addView(headerRow)

        val subTitle = TextView(activity).apply {
            text = "支援自動辨識與手動硬指定 Driver (解決 ATEN / 貼牌 / 特殊 VID:PID 線材)"
            setTextColor(txt1)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            setPadding(0, dp(4), 0, dp(10))
        }
        container.addView(subTitle)

        // Device Radio List
        val deviceSectionLabel = TextView(activity).apply {
            text = "1. 選擇 OTG USB 裝置"
            setTextColor(cyan)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(0, dp(4), 0, dp(6))
        }
        container.addView(deviceSectionLabel)

        val deviceListContainer = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = cardBackground()
            setPadding(dp(10), dp(8), dp(10), dp(8))
        }
        container.addView(deviceListContainer)

        val showHubsCheck = CheckBox(activity).apply {
            text = "顯示 USB Hub 集線器與其他非序列埠裝置 (如 05E3:0610)"
            setTextColor(txt1)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            isChecked = false
        }
        container.addView(showHubsCheck)

        // Driver Selector Spinner
        val driverSectionLabel = TextView(activity).apply {
            text = "2. 晶片驅動程式 (Driver)"
            setTextColor(cyan)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(0, dp(10), 0, dp(6))
        }
        container.addView(driverSectionLabel)

        val driverLabels = UsbSerialController.DRIVER_OPTIONS.map { it.label }
        val driverSpinner = Spinner(activity).apply {
            background = cardBackground(border, bg3)
            setPadding(dp(8), dp(6), dp(8), dp(6))
        }
        val spinnerAdapter = object : ArrayAdapter<String>(
            activity,
            android.R.layout.simple_spinner_item,
            driverLabels
        ) {
            override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                val v = super.getView(position, convertView, parent) as TextView
                v.setTextColor(txt0)
                v.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                v.setPadding(dp(6), dp(6), dp(6), dp(6))
                return v
            }

            override fun getDropDownView(position: Int, convertView: View?, parent: ViewGroup): View {
                val v = super.getDropDownView(position, convertView, parent) as TextView
                v.setBackgroundColor(bg2)
                v.setTextColor(if (position == 0) amber else txt0)
                v.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                v.setPadding(dp(12), dp(10), dp(12), dp(10))
                return v
            }
        }
        driverSpinner.adapter = spinnerAdapter
        container.addView(driverSpinner)

        val driverHintText = TextView(activity).apply {
            setTextColor(amber)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            setPadding(0, dp(5), 0, dp(4))
        }
        container.addView(driverHintText)

        // Multi-port Index Spinner (hidden if single port, shown when >1 or manual)
        val portRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(6), 0, dp(4))
        }
        val portLabel = TextView(activity).apply {
            text = "多埠通道 (Port Index):  "
            setTextColor(txt1)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
        }
        val portSpinner = Spinner(activity).apply {
            background = cardBackground(border, bg3)
            setPadding(dp(8), dp(4), dp(8), dp(4))
        }
        val portItems = listOf("Port 0 (預設單埠)", "Port 1", "Port 2", "Port 3")
        val portAdapter = object : ArrayAdapter<String>(
            activity,
            android.R.layout.simple_spinner_item,
            portItems
        ) {
            override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                val v = super.getView(position, convertView, parent) as TextView
                v.setTextColor(txt0)
                v.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                return v
            }

            override fun getDropDownView(position: Int, convertView: View?, parent: ViewGroup): View {
                val v = super.getDropDownView(position, convertView, parent) as TextView
                v.setBackgroundColor(bg2)
                v.setTextColor(txt0)
                v.setPadding(dp(12), dp(8), dp(12), dp(8))
                return v
            }
        }
        portSpinner.adapter = portAdapter
        portRow.addView(portLabel)
        portRow.addView(portSpinner)
        container.addView(portRow)

        // Control signals (DTR / RTS)
        val signalRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(6), 0, dp(4))
        }
        val dtrCheck = CheckBox(activity).apply {
            text = "DTR Enable  "
            setTextColor(txt0)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            isChecked = controller.getSavedDtr()
        }
        val rtsCheck = CheckBox(activity).apply {
            text = "RTS Enable"
            setTextColor(txt0)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            isChecked = controller.getSavedRts()
        }
        signalRow.addView(dtrCheck)
        signalRow.addView(rtsCheck)
        container.addView(signalRow)

        var currentDevices: List<UsbDeviceSummary> = emptyList()
        var selectedIndex = -1
        var resolvedCallbackFired = false

        var connectBtnRef: Button? = null

        fun updateDriverUIForSelection() {
            val item = currentDevices.getOrNull(selectedIndex)
            if (item == null) {
                driverHintText.text = "尚未偵測到 USB 裝置，請確認手機支援 OTG 且線材已插緊，再點「重新掃描」。"
                driverHintText.setTextColor(red)
                connectBtnRef?.isEnabled = false
                return
            }
            connectBtnRef?.isEnabled = true

            val preferredKey = item.savedDriverKey ?: "auto"
            val idx = UsbSerialController.DRIVER_OPTIONS.indexOfFirst { it.key == preferredKey }.coerceAtLeast(0)
            driverSpinner.setSelection(idx)

            if (item.autoDetectedDriverKey != null) {
                driverHintText.text = "✓ 自動辨識結果: ${item.autoDetectedDriverLabel}（若通訊異常可於上方手動改選其他驅動）"
                driverHintText.setTextColor(amber)
            } else if (item.savedDriverKey != null) {
                val lbl = UsbSerialController.driverLabelForKey(item.savedDriverKey)
                driverHintText.text = "✓ 已套用上次為此 VID:PID 儲存的驅動: $lbl"
                driverHintText.setTextColor(cyan)
            } else {
                driverHintText.text = "⚠ 未知的貼牌 VID:PID！請從上方下拉選單手動指定晶片驅動（如 ATEN 線請選 Prolific）"
                driverHintText.setTextColor(red)
            }
        }

        driverSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                val item = currentDevices.getOrNull(selectedIndex) ?: return
                val opt = UsbSerialController.DRIVER_OPTIONS[position]
                if (opt.key == "auto" && item.autoDetectedDriverKey == null) {
                    driverHintText.text = "⚠ 此裝置不在預設清單內，選 Auto 將無法連線，請手動挑選對應晶片（如 Prolific / FTDI / CH34x / CDC）"
                    driverHintText.setTextColor(red)
                } else if (opt.key != "auto") {
                    driverHintText.text = "→ 將強制使用 [${opt.label.substringBefore(" (")}] 開啟 (${item.vidPidHex})，並自動記住此設定"
                    driverHintText.setTextColor(cyan)
                }
            }

            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }

        fun rebuildDeviceList() {
            deviceListContainer.removeAllViews()
            currentDevices = controller.scanDevices(includeHubs = showHubsCheck.isChecked)

            if (currentDevices.isEmpty()) {
                selectedIndex = -1
                val emptyTv = TextView(activity).apply {
                    text = "目前未偵測到任何 OTG USB 序列埠裝置。\n• 請確認使用 OTG 轉接頭並已接上 RS232 線\n• 部分手機（如 OPPO / Vivo / OnePlus / Realme）需先到系統「設定 → 其他設定 → OTG 連接」手動開啟電源"
                    setTextColor(txt1)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                    setPadding(dp(4), dp(6), dp(4), dp(6))
                }
                deviceListContainer.addView(emptyTv)
                updateDriverUIForSelection()
                return
            }

            selectedIndex = 0
            val radioGroup = RadioGroup(activity).apply {
                orientation = LinearLayout.VERTICAL
            }

            currentDevices.forEachIndexed { idx, summary ->
                val badge = when {
                    summary.isHub -> "[USB Hub]"
                    summary.autoDetectedDriverKey != null -> "[自動: ${summary.autoDetectedDriverLabel}]"
                    summary.savedDriverKey != null -> "[記憶: ${UsbSerialController.driverLabelForKey(summary.savedDriverKey)}]"
                    else -> "[未知 VID:PID — 需手動選驅動]"
                }
                val rb = RadioButton(activity).apply {
                    id = View.generateViewId()
                    text = "${summary.displayTitle}\n${summary.vidPidHex}  $badge"
                    setTextColor(if (summary.isHub) txt1 else txt0)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                    typeface = Typeface.MONOSPACE
                    setPadding(dp(6), dp(8), dp(6), dp(8))
                    isChecked = (idx == 0)
                }
                rb.setOnClickListener {
                    selectedIndex = idx
                    updateDriverUIForSelection()
                }
                radioGroup.addView(rb)
            }

            deviceListContainer.addView(radioGroup)
            updateDriverUIForSelection()
        }

        rescanBtn.setOnClickListener { rebuildDeviceList() }
        showHubsCheck.setOnCheckedChangeListener { _, _ -> rebuildDeviceList() }

        // Action Buttons Row
        val actionRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END
            setPadding(0, dp(14), 0, dp(2))
        }

        val dialog = AlertDialog.Builder(activity)
            .setView(rootScroll)
            .setCancelable(true)
            .create()

        dialog.setOnCancelListener {
            if (!resolvedCallbackFired) {
                resolvedCallbackFired = true
                onCancelled()
            }
        }

        val cancelBtn = Button(activity).apply {
            text = "取消 (Cancel)"
            isAllCaps = false
            setTextColor(txt1)
            background = cardBackground(border, bg2)
            setPadding(dp(16), dp(8), dp(16), dp(8))
            setOnClickListener {
                dialog.cancel()
            }
        }

        val connectBtn = Button(activity).apply {
            text = "授權並選擇此埠 (Select Port)"
            isAllCaps = false
            setTextColor(Color.parseColor("#0E1113"))
            typeface = Typeface.DEFAULT_BOLD
            background = cardBackground(amber, amber)
            setPadding(dp(18), dp(8), dp(18), dp(8))
            val lp = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { leftMargin = dp(10) }
            layoutParams = lp

            setOnClickListener {
                val summary = currentDevices.getOrNull(selectedIndex) ?: return@setOnClickListener
                val chosenOption = UsbSerialController.DRIVER_OPTIONS[driverSpinner.selectedItemPosition]
                val effectiveDriverKey = if (chosenOption.key == "auto") {
                    summary.savedDriverKey ?: summary.autoDetectedDriverKey ?: ""
                } else {
                    chosenOption.key
                }

                if (effectiveDriverKey.isBlank()) {
                    driverHintText.text = "❗ 此裝置無法自動判斷晶片，請先在「2. 晶片驅動程式」下拉選單手動挑選一個驅動再按連線！"
                    driverHintText.setTextColor(red)
                    return@setOnClickListener
                }

                val dtr = dtrCheck.isChecked
                val rts = rtsCheck.isChecked
                controller.saveControlLinePrefs(dtr, rts)
                controller.saveDriverForDevice(summary.vendorId, summary.productId, chosenOption.key)

                val choice = SelectedPortChoice(
                    summary = summary,
                    driverKey = effectiveDriverKey,
                    driverLabel = UsbSerialController.driverLabelForKey(effectiveDriverKey),
                    portIndex = portSpinner.selectedItemPosition,
                    enableDtr = dtr,
                    enableRts = rts
                )

                resolvedCallbackFired = true
                dialog.dismiss()
                onSelected(choice)
            }
        }

        connectBtnRef = connectBtn
        actionRow.addView(cancelBtn)
        actionRow.addView(connectBtn)
        container.addView(actionRow)

        rebuildDeviceList()
        dialog.show()
    }
}
