# 使用說明截圖（維護者用）

`zh-TW.md`、`en.md` 的插圖放在 `images/<語言>/`，由 `scripts/guide_images.ps1` 從原始截圖產生（裁切、縮小、編號標註、遮掉桌布）。UI 改版時重新截圖並重跑腳本，不要手動修圖。

## 目前的截圖（2026-12-03）

- 來源：模擬器 `SonicLibre_Phone`（Pixel 7，1080×2400、420 dpi，Android 16）；車機畫面在同一台模擬器以 `wm size 1280x720`、`wm density 160` 拍攝後還原。
- 版本：Release 版（0.1.0，本機以 debug 金鑰簽署，只用於截圖）。
- 外觀：**深色主題**（系統深色模式，App 主題「系統預設」），Dynamic Color 關閉；App 語言與說明語言一致。
- 示範資料：以匯入音效設定檔建立兩個自訂音效（繁中「開車」「耳機」、英文「Driving」「Headphones」）。

**2026-12-12**：重拍 `overlay-quick`（展開音效清單）、`overlay-adjust`，新增 `correction`、`output`、`quicksettings`、`export`（兩種語言），並重拍 F-Droid 第 4 張（設定頁與聆聽檢查）；來源是 0.3.0 的 Release 版。其餘圖片仍是上列 2026-12-03 版本。只重做部分圖片時用腳本的 `-Only` 參數。

**2026-12-14**：重拍 `eq-bottom`、`overlay-quick`、`overlay-adjust`（兩種語言；新增「音調與平衡」、移除「隱藏按鈕」）。來源是實機 Xiaomi 14T Pro（1220×2712），裝本機以 debug 金鑰簽署的 Release 版。原始圖先縮成 1080 寬；`eq-bottom` 與 `overlay-adjust` 超過一個畫面，分次捲動拍攝後依重疊列接成一張再交給腳本。`eq-bottom` 拍攝時先關閉浮動面板，避免按鈕遮住內容。

示範用的耳機校正檔是自製的「Demo Headphones」，不使用 AutoEq 的資料。快速設定截圖只保留 SonicLibre 的磚塊，其他磚塊與通知由腳本塗掉。

## 拍攝方式

1. 安裝 Release 版，`adb shell cmd uimode night yes`（只在模擬器）。
2. 設定 App 語言：`adb shell cmd locale set-app-locales com.soniclibre.app --locales zh-TW`（英文為 `en-US`）。
3. 以 `adb exec-out screencap -p > <語言>/<id>.png` 拍全螢幕原始截圖，存到本機的原始截圖資料夾（不進版控）。另外拍三張桌面上的浮動按鈕：`btn-confirmed.png`（已確認）、`btn-unconfirmed.png`（未確認，清除 App 資料後第一次啟動）、`btn-off.png`（等化器關閉），按鈕位置在 (995, 1020)。
4. 執行 `powershell -File scripts\guide_images.ps1 -RawDir <原始截圖資料夾>`。畫面位置改變時，修改腳本中該張的裁切範圍、標註位置或保留區域。

注意事項：

- 不要在使用者的手機上改 `wm size`／`wm density`。
- 不得出現第三方著作：桌面類截圖（浮動按鈕、小工具、浮動面板）由腳本只保留 SonicLibre 自己的元件，其餘塗成深色；不要截其他 App 的畫面或專輯封面。
- 對話框截圖只裁切對話框本身；通知只裁切 SonicLibre 的通知卡片。
- 圖片授權由 `REUSE.toml` 標註（`docs/user-guide/images/**`）。

## F-Droid 商店截圖

`fastlane/metadata/android/{en-US,zh-TW}/images/phoneScreenshots/1～5.png` 直接使用同一批原始截圖（不裁切、不標註）：1 `eq-top`、2 `eq-bottom`、3 `presets-list`、4 `listening-1`、5 `car`。桌面類截圖（浮動面板、小工具）背景有其他 App 的圖示，通知截圖是系統通知欄，都不放進商店。其他語系沒有截圖時，F-Droid 顯示英文截圖。

**2026-12-14**：重拍第 2 張（兩種語言），畫面包含「音調與平衡」卡片。來源是實機 Xiaomi 14T Pro 的 0.3.0 Debug 版（等化器頁與 Release 版相同），低音 +3.0 dB、高音 +2.0 dB；縮成 1080×2400，頂端 122 px 的狀態列沿用原截圖，避免帶入手機的通知圖示。導覽列為實機的三鍵導覽。

## 清單

| 圖片 | 章節 | 畫面 |
|---|---|---|
| eq-drag + overlay-adjust | 開頭 | 主畫面與展開的浮動面板 |
| quickstart-1 | 快速開始 | 第一次開啟的主畫面，含「未確認」提示與「檢查」 |
| quickstart-2 | 快速開始 | 展開的常駐通知（三個按鈕） |
| listening-1～3 | 聆聽檢查 | 說明與「開始」、進行中、結束後的問題 |
| eq-top、eq-bottom | 調整等化器 | 主畫面上下兩半，標註 1～8 |
| eq-drag | 調整等化器 | 拖曳推桿頭後出現的變更內容與「復原」 |
| presets-list | 使用音效 | 音效頁，選取自訂音效 |
| backup-conflict | 使用音效 | 匯入時名稱重複的選擇 |
| export | 使用音效 | 匯出前勾選音效的對話框 |
| correction | 耳機與輸出裝置 | 耳機校正卡片（已匯入） |
| output | 耳機與輸出裝置 | 主畫面上方的目前輸出裝置 |
| quicksettings | 通知、快速設定與小工具 | 快速設定的「等化器」磚塊 |
| overlay-collapsed、overlay-quick、overlay-adjust | 浮動面板 | 浮動按鈕、快速面板（展開音效清單）、展開「調整（dB）」 |
| widgets | 通知與小工具 | 4×2 小工具 |
| keep-running | 持續執行 | 「讓 SonicLibre 持續執行」對話框 |
| overlay-colors | 看懂狀態 | 三種顏色的浮動按鈕（不分語言） |
| car | 車機 | 車機橫向的等化器頁 |

## 尚未拍攝

- **拖曳移除時出現的 ✕**：模擬器截圖中看不到拖曳時的移除區（實機 2026-12-01 已驗證功能正常），只保留文字說明。可在實機上拍攝後補上。
- **系統「顯示在其他應用程式上層」設定頁**：系統畫面依手機與語言而異，只保留文字說明。
- **2×1 小工具**：只放了 4×2 小工具的圖。
- **動畫**：本機沒有 ffmpeg，推桿拖曳以「拖曳後」的靜態截圖呈現。
