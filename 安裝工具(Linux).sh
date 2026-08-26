#!/bin/bash
# 自動定位到腳本所在的資料夾
cd "$(dirname "$0")"

echo "------------------------------------------------"
echo "  RS232 Terminal V4 本地伺服器啟動中..."
echo "  請勿關閉此視窗，否則初次安裝會失敗。"
echo "------------------------------------------------"

# 在背景自動開啟預設瀏覽器並導向工具網址
xdg-open http://localhost:8899/RS232Terminal.html &

# 使用 Python 啟動伺服器，自動處理 .js 與 .json 的 MIME 類型
python3 -m http.server 8899