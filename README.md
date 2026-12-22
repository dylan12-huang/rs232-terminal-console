# RS232 Terminal Console V4.2

一個純前端、透過瀏覽器 **Web Serial API** 直接與序列埠裝置通訊的 RS232 終端機工具，不需安裝任何軟體。
A browser-based RS232 terminal that talks to serial devices directly via the **Web Serial API** — no installation required.

🔗 **線上使用 / Live Demo**（會先看到選擇畫面，可挑選要開啟的介面風格 / a chooser page lets you pick a UI style）
https://dylan12-huang.github.io/rs232-terminal-console/

---

## 需求 / Requirements

- 瀏覽器需為 **Chrome 89+** 或 **Edge 89+**（Web Serial API 限制，Firefox / Safari 不支援）
- Requires **Chrome 89+** or **Edge 89+** (Web Serial API is not supported by Firefox or Safari)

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

提供原生 Android APK（內嵌 Style 2 介面與 USB OTG 序列埠驅動），**免 Root、不需依賴手機瀏覽器的 Web Serial 支援**：

- **多晶片驅動支援**：內建 Prolific（PL2303 / PL2303G / HXN / ATEN UC232）、FTDI、Silicon Labs CP210x、WCH（CH340 / CH341 / CH343 / CH9102）、USB CDC-ACM、GSM Modem、ChromeOS CCD，並支援在連線視窗**手動指定 Driver**、多埠通道（Port 0–3）與 DTR / RTS 訊號控制。
- **手機實戰優化**：固定橫向沉浸全螢幕（支援左右 180° 翻轉配合 OTG 接線）、連線時背景常駐保護（切回首頁自動暫停 Polling 並取消 Trigger 延遲送出，保留 RX 記錄）、注音符號全形自動轉半形（排除中文備註欄），並支援 CSV / JSON 匯出與匯入。
- **下載方式 / Download**：前往本專案的 [Actions → Build Android APK](https://github.com/dylan12-huang/rs232-terminal-console/actions/workflows/build-apk.yml)，點選最新一筆綠色勾選的執行紀錄，於頁面底部 **Artifacts** 下載解壓安裝。

*(部分 Android 手機如 OPPO / Vivo / OnePlus / Realme 使用前需先於系統「設定 → 其他設定 → OTG 連接」開啟供電。)*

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
