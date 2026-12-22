# RS232 Terminal Console V4.2

一個純前端、透過瀏覽器 **Web Serial API** 直接與序列埠裝置通訊的 RS232 終端機工具，不需安裝任何軟體。
A browser-based RS232 terminal that talks to serial devices directly via the **Web Serial API** — no installation required.

🔗 **線上使用 / Live Demo**（會先看到選擇畫面，可挑選要開啟的介面風格 / a chooser page lets you pick a UI style）
https://dylan12-huang.github.io/rs232-terminal-console/

📱 **Android 手機版下載 / Android APK Download**（免登入 / no sign-in needed）
https://github.com/dylan12-huang/rs232-terminal-console/releases/latest

---

## 需求 / Requirements

**電腦版 / Desktop**
- 瀏覽器需為 **Chrome 89+** 或 **Edge 89+**（Web Serial API 限制，Firefox / Safari 不支援）
- Requires **Chrome 89+** or **Edge 89+** (Web Serial API is not supported by Firefox or Safari)

**Android 手機版 / Android**
- **Android 7.0 以上**、手機支援 USB OTG，並準備 OTG 轉接頭與 USB 轉序列埠線
- **Android 7.0+**, a phone with USB OTG support, an OTG adapter, and a USB-to-serial cable

---

## 功能 / Features

### 🔌 連線設定 / Connection Settings
可設定 Baud Rate、Data Bits、Stop Bits、Parity；首次連線授權後會自動記住裝置，下次開啟自動連線。
Configure Baud Rate, Data Bits, Stop Bits, and Parity. After the first authorized connection, the tool remembers the device and auto-connects on the next launch.

### 📝 發送指令 / Send Commands
最多 20 組可自訂指令，各自支援 HEX / DEC / ASCII 格式與備註；反白 HEX 文字可自動計算校驗碼（SUM-8 / SUM-16 / XOR-8 / 2's Complement / CRC-16）。
Up to 20 customizable commands, each in HEX / DEC / ASCII format with its own note. Select hex text to auto-calculate a checksum (SUM-8 / SUM-16 / XOR-8 / 2's Complement / CRC-16).

### ⚡ 自動觸發 / Auto Triggers
最多 10 組規則：當 RX 資料符合條件時，自動發送指令、插入彩色備註、動態切換輪詢指令，或停止輪詢並跳出警告。
Up to 10 rules. When incoming RX data matches a condition, automatically send a command, insert a colored note, swap a polling slot's command, or stop polling with an alert.

### 📈 資料繪圖 / Data Plotter
3 個獨立 Channel，共用 Header Filter 與封包長度；每個 Channel 可獨立設定 Byte 篩選（依指定位置的 byte 值將不同類型封包分流到不同 Channel）、資料位址／長度／型態／大小端／倍率／Y 軸範圍，即時繪圖並支援匯出 CSV。
3 independent channels sharing a header filter and packet length. Each channel independently sets a byte filter (route different packet types to different channels by byte value), data offset/length/type/endianness/multiplier/Y-range, with live plotting and CSV export.

### 🔄 自動輪詢 / Auto Polling
10 組輪詢插槽（可擴充至 20 組），各自設定間隔時間與執行次數；輪詢執行中仍可手動插隊發送。
10 polling slots (expandable to 20), each with its own interval and repeat count. Manual commands can still be sent while polling is active.

### 📄 通訊記錄 / Communication Log
即時顯示 TX / RX，最多 5000 筆（虛擬捲動維持效能）；支援 HEX / DEC / ASCII 切換、時間戳記、ΔT、TX/RX 篩選、Ctrl+F 快速搜尋，可獨立成懸浮視窗，並支援 CSV 匯出。
Live TX/RX log with up to 5000 entries (virtual scrolling for performance). Supports HEX/DEC/ASCII toggling, timestamps, delta-time, TX/RX filtering, Ctrl+F quick search, a floating window mode, and CSV export.

---

## 安裝為桌面 App（PWA）/ Install as a Desktop App (PWA)

1. 用 Chrome 或 Edge 開啟上方的線上連結，在選擇畫面挑一種介面風格 / Open the live demo link above in Chrome or Edge, and pick a UI style on the chooser page
2. 點網址列右側的安裝圖示（或瀏覽器選單 →「安裝應用程式」）/ Click the install icon in the address bar (or browser menu → "Install app")
3. 完成後桌面會出現獨立的應用程式圖示 / A standalone app icon will appear on your desktop

兩種風格各自有獨立的安裝身份，可以同時安裝、互不影響。
Each style has its own installable identity — both can be installed side by side without conflicting.

**更新方式 / Updating**：工具更新後，只要**完全關閉並重新開啟**應用程式（不是切換分頁），瀏覽器會自動偵測並套用新版本，不需要移除重裝。
After the tool is updated, simply **fully close and reopen** the app (not just switch tabs) — the browser automatically detects and applies the new version. No need to uninstall and reinstall.

---

## Android 手機版（APK）/ Android App (APK)

Android App，內嵌 Style 2 介面與 USB OTG 序列埠驅動，**免 Root、不需依賴手機瀏覽器的 Web Serial 支援**。
An Android app that bundles the Style 2 UI with USB OTG serial drivers — **no root, and no Web Serial support needed in the phone's browser**.

### 下載與安裝 / Download & Install

1. 到 [Releases](https://github.com/dylan12-huang/rs232-terminal-console/releases/latest) 下載 `RS232-Terminal-Console-vX.X.X.apk` / Download the `.apk` from [Releases](https://github.com/dylan12-huang/rs232-terminal-console/releases/latest)
2. 在手機上點開檔案；若系統阻擋，請允許該瀏覽器或檔案管理員「安裝未知應用程式」/ Open the file on your phone. If Android blocks it, allow your browser or file manager to "Install unknown apps"
3. 用 OTG 轉接頭接上 USB 轉序列埠線，開啟 App 後點連線，並允許 USB 存取 / Plug in the USB-to-serial cable through an OTG adapter, open the app, tap Connect, and allow USB access

更新時直接安裝新版 APK 即可，不需先移除舊版。
To update, just install the newer APK over the existing one.

> 部分手機（如 OPPO / Vivo / OnePlus / Realme）需先在系統設定中開啟「OTG 連接」，選單位置依機型而異。
> Some phones (e.g. OPPO / Vivo / OnePlus / Realme) require turning on "OTG connection" in system settings first; the menu location varies by model.

### 支援晶片 / Supported Chips

Prolific（PL2303 / PL2303G / HXN / ATEN UC232）、FTDI、Silicon Labs CP210x、WCH（CH340 / CH341 / CH343 / CH9102）、USB CDC-ACM、GSM Modem、ChromeOS CCD。
可在連線視窗手動指定 Driver、選擇多埠通道（Port 0–3），以及控制 DTR / RTS。
In the connection dialog you can also pick a driver manually, choose a channel on multi-port adapters (Port 0–3), and control DTR / RTS.

### 手機版特性 / Mobile Behavior

- 固定橫向全螢幕，可左右 180° 翻轉以配合接線方向 / Full-screen landscape that flips 180° to suit the cable direction
- 切到背景時自動停止 Polling，也不送出 Trigger 指令，RX 仍持續記錄；回到 App 後需手動重新開始 Polling / Going to the background stops polling and blocks trigger sends while RX keeps logging; restart polling manually when you return
- 全形英數與符號自動轉半形（備註欄除外）/ Full-width characters are converted to half-width automatically (except in note fields)
- 支援 CSV / JSON 匯出與匯入 / CSV and JSON export and import

---

## 本機離線使用 / Run Locally (Offline)

也可以下載整個資料夾，執行對應腳本啟動本機伺服器：
You can also download the whole folder and run the matching script to start a local server:

- **Windows**：雙擊 `安裝工具(Windows).bat`
- **Linux**：先執行 `linux_setup.sh` 設定序列埠權限與桌面捷徑，之後用 `安裝工具(Linux).sh` 啟動；詳見 `Linux_README.txt`

---

## 教學文件 / Documentation

詳細操作教學請見：[`RS232Terminal_使用教學.pptx`](./RS232Terminal_使用教學.pptx)
For a detailed walkthrough, see: [`RS232Terminal_使用教學.pptx`](./RS232Terminal_使用教學.pptx)

---

## 意見回饋 / Feedback

有問題或建議歡迎到 [Discussions](https://github.com/dylan12-huang/rs232-terminal-console/discussions) 留言，或用 [Issues](https://github.com/dylan12-huang/rs232-terminal-console/issues) 回報問題。
Feel free to leave feedback in [Discussions](https://github.com/dylan12-huang/rs232-terminal-console/discussions), or report issues via [Issues](https://github.com/dylan12-huang/rs232-terminal-console/issues).
