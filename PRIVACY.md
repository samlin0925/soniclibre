# SonicLibre 隱私說明

SonicLibre 不收集、不儲存、也不傳送任何個人資料。App 沒有網路權限（`INTERNET`），所有功能都在裝置上離線運作，沒有任何分析、追蹤或崩潰回報 SDK，也不需要帳號。

## 權限與用途
| 權限 | 用途 |
|---|---|
| `MODIFY_AUDIO_SETTINGS` | 建立並控制等化器、Bass Boost、Virtualizer 等音效。 |
| `FOREGROUND_SERVICE`、`FOREGROUND_SERVICE_SPECIAL_USE` | 以前景服務在背景持續運作，讓你在其他 App 聽音樂時等化器仍然生效。服務執行期間會顯示常駐通知。 |
| `POST_NOTIFICATIONS`（Android 13 以上） | 顯示常駐通知與快速控制（開關等化器、浮動面板、停止）。可以拒絕；拒絕後等化器仍可運作，只是看不到通知控制。 |
| `RECEIVE_BOOT_COMPLETED` | 選用的「開機後自動啟動」（預設關閉）：裝置開機完成時啟動等化器，例如車機每次發動時。關閉此選項時，SonicLibre 收到開機通知後不做任何事。 |
| `SYSTEM_ALERT_WINDOW`（顯示在其他應用程式上層） | 選用的浮動面板，讓你不必切回 SonicLibre 就能調整等化器。需在系統設定中由你手動允許；不允許時只是無法使用浮動面板。面板只顯示 SonicLibre 自己的控制項，不讀取其他 App 的畫面內容。 |

## 套件可見性（`<queries>`）
SonicLibre 宣告可查詢「有桌面圖示的 App」，只用於把播放器的套件名稱（例如 `com.spotify.music`）顯示成 App 名稱（例如「Spotify」）。不會讀取、儲存或傳送已安裝 App 的清單。

## 音訊
- SonicLibre 優先把等化器套用到系統的全域音訊輸出，這只是請系統處理聲音，不會取得音訊內容。
- 播放器開始播放時會廣播自己的音訊 session ID 與套件名稱，SonicLibre 只讀取這兩項資訊，用來套用音效及顯示「已套用到哪個 App」。
- 判斷裝置是否支援全域音效時，只檢查音效是否建立成功，並請你親自聆聽確認；不使用麥克風、不錄製或擷取播放中的聲音。你的回答會連同裝置的系統版本識別碼（`Build.FINGERPRINT`，用來在系統更新後重新確認）存在裝置上。
- SonicLibre 不讀取、不錄製、不分析、也不上傳任何音訊內容。
- 不使用 `NotificationListenerService`、`AccessibilityService` 或 `DUMP` 權限偵測播放狀態。

## 輸出裝置
- 為了「依輸出裝置記住 EQ」（預設關閉），SonicLibre 透過 Android 的音訊裝置清單讀取目前輸出的**類型與產品名稱**（例如「藍牙裝置 WH-1000XM4」）。不需要任何權限，不讀取藍牙位址，也不掃描或連線藍牙裝置。
- 開啟此功能後，裝置名稱與該裝置的 EQ 設定只存在你的裝置上（`datastore/output_profiles.json`）；可在設定中「忘記其他裝置」刪除。

## 耳機校正
- 耳機校正檔（AutoEq 的 `.txt` 檔）只讀取你在系統檔案選擇器中選擇、或從其他 App 開啟／分享並確認的那一個檔案；內容、檔名、匯入日期與檔案日期（來源有提供時）存在裝置上。SonicLibre 不內建、不下載任何 AutoEq 資料；「到 autoeq.app 尋找檔案」只是用你的瀏覽器開啟網站，SonicLibre 本身仍沒有網路權限。

## 資料保存
設定與自訂預設只存放在裝置上（包括背景執行與開機自動啟動的選擇）。匯出預設時，檔案只寫到你在系統檔案選擇器中選擇的位置；匯入時只讀取你選擇的那一個檔案。分享預設時，檔案先寫到 App 自己的暫存區（超過一天的舊檔在下次分享時刪除），只有你在分享選單中選的 App 能讀取那一個檔案。Android 的自動備份可能會備份這些設定（由系統與你的 Google 帳號設定決定，SonicLibre 本身不上傳任何資料）。
