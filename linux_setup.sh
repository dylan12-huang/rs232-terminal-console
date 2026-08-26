#!/bin/bash
# 取得目前資料夾的絕對路徑
DIR="$( cd "$( dirname "${BASH_SOURCE[0]}" )" >/dev/null 2>&1 && pwd )"

echo "[1/3] 正在將使用者加入序列埠群組 (dialout)..."
sudo usermod -a -G dialout $USER

echo "[2/3] 正在設定腳本執行權限..."
chmod +x "$DIR/安裝工具(Linux).sh"

echo "[3/3] 正在生成桌面啟動圖示..."
# 自動偵測桌面路徑（相容英文 Desktop 與中文 桌面）
if [ -d "$HOME/Desktop" ]; then
    DESKTOP="$HOME/Desktop"
elif [ -d "$HOME/桌面" ]; then
    DESKTOP="$HOME/桌面"
else
    DESKTOP="$HOME/Desktop"
    mkdir -p "$DESKTOP"
fi

DESKTOP_FILE="$DESKTOP/RS232_Terminal.desktop"

cat <<EOF > "$DESKTOP_FILE"
[Desktop Entry]
Name=RS232 Terminal V4
Comment=Launch RS232 PWA Tool
Exec=$DIR/安裝工具(Linux).sh
Icon=$DIR/icon-512.png
Terminal=true
Type=Application
Categories=Development;
EOF

# 給予執行權限
chmod +x "$DESKTOP_FILE"

# 標記為受信任（GNOME 需要此步驟，否則雙擊只會顯示文字而非執行）
if command -v gio &>/dev/null; then
    gio set "$DESKTOP_FILE" metadata::trusted true
fi

echo "------------------------------------------------"
echo "設定完成！桌面捷徑已建立於：$DESKTOP"
echo "1. 請【登出並重新登入】系統，序列埠權限才會生效。"
echo "2. 重新登入後，直接雙擊桌面上的 'RS232 Terminal V4' 即可啟動。"
echo "3. 若雙擊後仍只顯示文字，請右鍵點擊檔案選擇「允許啟動」。"
echo "------------------------------------------------"