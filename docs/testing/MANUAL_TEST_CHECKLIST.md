# SonicLibre — 手動測試清單

自動化測試（Unit Test、Lint）測不到的項目。每次正式發布前，以及修改相關功能後，逐項執行並勾選；結果記錄到 `docs/testing/TEST_REPORT.md`，App 相容性記錄到 `docs/testing/COMPATIBILITY.md`。

- 每一項都寫明「步驟 → 預期結果」。結果不符時開 Issue 回報，並標示嚴重度（Blocker／Critical／Major／Minor）。
- 測不了的項目標示「未測試」及原因，不可視為通過。
- 「聽」代表必須實際聆聽確認，只看 UI 數值或 `dumpsys` 不算生效。

## 0. 準備

- [ ] 安裝要測的版本：Debug（`app-debug.apk`，套件名稱 `com.soniclibre.app.debug`），**正式發布前另測 Release 版**（`app-release`，簽署後安裝，套件名稱 `com.soniclibre.app`）
- [ ] 記錄裝置：廠牌、型號、Android 版本與 API、ROM（HyperOS、One UI…）、輸出（喇叭／有線耳機／藍牙）
- [ ] 無線偵錯：手機開啟「無線偵錯」並保持解鎖（螢幕自動鎖定 ≥ 10 分鐘）；`adb pair`／`adb connect` 的 Port 每次可能不同
- [ ] 安裝至少三個串流 App：Spotify、YouTube Music、KKBOX（或其他），並準備好可以播放的內容
- [ ] **不要在使用者手機上用 `wm size`／`wm density`**；平板、車機尺寸用模擬器（第 10 節）
- [ ] 小米手機會丟棄 ADB 模擬的點擊，對話框請手動操作

常用命令：

```powershell
adb shell dumpsys media.audio_flinger          # 效果掛在哪個 session、是否 ACTIVE
adb shell dumpsys activity services com.soniclibre.app.debug   # 前景服務與類型
adb shell cmd locale set-app-locales com.soniclibre.app.debug --locales ja   # 切換 App 語言
adb logcat -s SonicLibre                        # App 記錄（debug 版有詳細記錄）
```

## 1. 第一次啟動與全域優先

- [ ] 全新安裝後開啟 App → 前景服務啟動，通知出現；`audio_flinger` 在 session 0 看到 SonicLibre 的效果且 ACTIVE
- [ ] 先在串流 App 播放音樂，**之後**才開啟 SonicLibre → 不需暫停再播放，調整 EQ 就聽得到變化（聽）
- [ ] 全域模式下串流 App 送出 session 廣播 → 已連接 App 清單顯示該 App 為「Bypassed」，該 session 沒有另外掛效果（不重複處理）
- [ ] Settings「Apply to」切到「Only apps that connect」→ session 0 的效果釋放，改掛在 App 的 session；切回後反之
- [ ] Debug：Developer tools「Simulate: global audio unsupported」→ 顯示不支援的橫幅，改用廣播後備
- [ ] 浮動按鈕三種顏色（生效、未確認、未生效）與 Equalizer 頁橫幅、通知文字一致

## 2. 聆聽測試

- [ ] Equalizer 頁「未確認」橫幅的「Check」→ 對話框說明 → 播放音樂後開始 → 交替時聽得出明顯差異（喇叭與耳機各一次）（聽）
- [ ] 回答「有差異」→ 橫幅消失、浮動按鈕變為已確認；重開 App 後答案保留
- [ ] 回答「沒有差異」→ 改用 App Session，畫面說明目前的套用範圍
- [ ] 測試途中取消、關閉對話框 → EQ 設定還原成測試前（聽）
- [ ] Settings 重新測試，未作答就關閉 → 仍維持先前「沒有差異」的結果
- [ ] 服務停止或「Only apps that connect」時開啟測試 → 顯示無法測試的原因

## 3. EQ 與音效引擎（聽）

用 Debug 版 Settings → Developer tools 的測試訊號（粉紅噪音、60 Hz、1 kHz、10 kHz），或串流 App。

- [ ] EQ 開關：關閉時聲音回到原狀，開啟時恢復
- [ ] 各頻段拉高／拉低時，對應頻率明顯改變（60 Hz 測試訊號配低頻段、10 kHz 配高頻段）
- [ ] DynamicsProcessing：5 段與 10 段切換後曲線大致保持；前級增益改變整體音量；限幅器開啟時大幅提升不會破音
- [ ] Developer tools 強制切換 Equalizer 引擎 → `audio_flinger` 中 DynamicsProcessing 釋放、Equalizer ACTIVE，聲音仍正確；切回自動
- [ ] Bass Boost、Virtualizer 開關與強度（裝置支援時）；不支援時 UI 顯示不支援
- [ ] 音調與平衡：低音 ±12 dB 時 60 Hz 測試訊號明顯變大／變小、1 kHz 幾乎不變；高音同理用 10 kHz；切換預設、重設頻段時三項不變；「重設」回到中間
- [ ] 左右平衡（耳機）：往左拖右耳變小聲、拖到底右耳無聲；往右相反；置中兩耳相同；全域與廣播後備模式都要測；EQ 總開關關閉時平衡也旁路
- [ ] Developer tools 強制 Equalizer 引擎 → 平衡顯示無法使用；低音／高音仍改變聲音（疊加到裝置頻段）
- [ ] 聆聽測試期間低音／高音／平衡暫停，結束後恢復
- [ ] 內建預設逐一切換，聲音符合名稱；記錄需要微調的曲線（06 要求）
- [ ] 記錄裝置的 EQ 引擎、Equalizer 頻段數、增益範圍、BassBoost／Virtualizer 支援（填入 `TEST_REPORT.md` 裝置矩陣）

## 4. 廣播後備（「Only apps that connect」）

- [ ] 串流 App 播放 → 已連接清單出現 App 名稱與套件名稱，EQ 生效（聽）
- [ ] 兩個 App 同時播放（例如串流 App＋測試訊號）→ 兩個 session 都 ACTIVE，EQ 同時套用
- [ ] 切歌、暫停、恢復播放、關閉 App → session 正確釋放與重建；`audio_flinger` 沒有殘留效果
- [ ] 先播放、後啟動 SonicLibre → 顯示「暫停再播放」提示；暫停再播放後生效

## 5. 背景服務與通知

- [ ] 通知按鈕：開關 EQ、顯示／隱藏浮動面板、停止 → 立即反映在 App、浮動面板、小工具
- [ ] 通知「停止」後重開 App → 不會自動啟動；按 Start 或開啟開關後恢復
- [ ] 鎖定螢幕 30 分鐘以上，EQ 持續生效（聽）
- [ ] 切換到其他 App 30 分鐘以上，EQ 持續生效（聽）
- [ ] 長時間運作 2 小時以上：沒有崩潰；`audio_flinger` 中 SonicLibre 的效果數量沒有一直增加；`adb shell dumpsys meminfo com.soniclibre.app.debug` 的記憶體沒有持續上升
- [ ] 系統終止後重建：App 在背景時以 `adb shell run-as com.soniclibre.app.debug kill -9 <pid>`（pid 用 `adb shell pidof com.soniclibre.app.debug` 取得；`am kill` 不會終止有前景服務的程序）→ 服務重建並重新套用效果；或在 Android 12+ 被拒絕時停止且**不崩潰**（`logcat` 出現「Not allowed to run in the foreground」），下次開 App 會再啟動（2026-12-01 修正）

## 6. 浮動面板

- [ ] 權限：未授權時開啟 → 前往系統設定；授權後面板出現；拒絕時說明原因
- [ ] 拖曳、放開後吸附左右邊緣；點按展開，點面板外或返回鍵收合
- [ ] 預設選擇器：按鈕顯示目前預設（手動調整後加「（已修改）」）；展開清單時目前預設打勾且看得到；選擇後收合並套用；重開面板時為收合；EQ 關閉時不可按；大字體、TalkBack、很多自訂預設時可捲動
- [ ] 展開「Adjust (dB)」→ 前級增益、所有頻段、音調與平衡、Bass Boost／Virtualizer 可調，與主畫面同步
- [ ] 拖曳時下方中央出現移除區 → 拖入時吸附、放大並有觸覺回饋；拖出後恢復；放開後關閉並顯示 Toast
- [ ] 移除區顯示時，不會攔截下層 App 的觸控
- [ ] 關閉後從通知或 Settings 再開啟 → 按鈕回到拖曳前的位置
- [ ] 手勢導覽與三鍵導覽下，移除區都避開導覽列
- [ ] 螢幕旋轉後，按鈕被拉回畫面內
- [ ] 面板顯示中撤銷「顯示在其他應用程式上層」權限 → 面板消失、不崩潰

## 7. 桌面小工具

- [ ] 小工具清單有兩個項目（2×1、4×2）及正確的預覽圖
- [ ] 拖到桌面後立即顯示正確狀態；調整大小時切換小／中版面
- [ ] 開關 EQ、上一個／下一個預設（含自訂預設），即時反映在聲音、App、通知、浮動面板，反之亦然
- [ ] 服務停止時點小工具 → 啟動服務；無法啟動時顯示 Toast
- [ ] 重開機、App 更新後顯示正確狀態
- [ ] 深淺色、Android 12+ 系統配色與圓角

## 8. 開機自動啟動與省電

- [ ] Settings 開啟「Start after restart」→ 重開機並解鎖後，服務自動啟動並套用 EQ（聽）
- [ ] 關閉此選項，或重開機前已停止服務 → 不會自動啟動
- [ ] 小米「自啟動」未允許時，是否收得到開機廣播（記錄結果）
- [ ] Android 14／15：開機啟動時沒有 `ForegroundServiceStartNotAllowedException`（`logcat`）
- [ ] 省電引導：電池最佳化狀態正確，從系統設定返回後更新；「Open battery settings」與廠商自啟動頁能開啟（沒有該頁時退回 App 資訊頁或顯示「沒有此設定頁」）
- [ ] 記錄測試機廠商的省電限制下，服務能否持續運作

## 9. 資料保存與預設

- [ ] 調整 EQ 開關、曲線、前級增益、限幅器、頻段數、低音、高音、左右平衡、Bass Boost、Virtualizer、選擇的預設、主題、Dynamic Color、浮動面板與按鈕位置 → 重開 App、強制停止、重開機後全部還原並實際套用（聽）
- [ ] 自訂預設：建立、重新命名、以目前 EQ 更新、刪除＋復原 → 重開後仍在
- [ ] 匯出全部自訂預設到「下載」資料夾與 Google Drive → 檔案可開啟、內容為 JSON
- [ ] 匯出清單：預設全選、全選／全不選、部分勾選 → 檔案只含勾選的預設；沒有勾選時兩個按鈕不可按
- [ ] 匯出清單「分享」與 Presets 頁 ⋮「分享」→ 分享選單開啟；傳到 Gmail／Google Drive／藍牙後檔名正確、內容完整、可再匯入
- [ ] 匯入剛才的檔案：名稱衝突時「保留兩者／略過／覆蓋」三種處理都正確
- [ ] 匯入另一台裝置（不同頻段數）匯出的檔案 → 曲線大致保持
- [ ] 匯入錯誤檔案（圖片、其他 App 的 JSON、超過 1 MB）→ 顯示原因，不崩潰
- [ ] 字體 200% 時匯入對話框可以捲動
- [ ] **Release 版**重做本節前兩項（確認 R8 混淆後 DataStore 讀寫正常）

## 10. 版面與顯示（模擬器）

用 Android Emulator（AVD），不可在使用者手機上改 `wm size`。

- [x] 手機直式、橫式：Equalizer 滑桿不需捲動即可操作（2026-12-02 模擬器）
- [x] 平板直式、橫式：Navigation Rail、雙欄（2026-12-02 模擬器）
- [x] 車機 1024×600、1280×720、1920×720：Navigation Rail、版面不被裁切（2026-12-02 模擬器；推桿不需捲動）
- [x] 分割畫面：頻段列水平捲動與垂直滑桿手勢不衝突（2026-12-02 模擬器以窄視窗模擬，修正後）
- [x] 字體 100%、130%、200%：文字不被裁切（2026-12-02 模擬器，修正後）。顯示大小、對話框捲動未測
- [x] 深色、淺色、跟隨系統；切換後畫面立即更新（2026-12-02 模擬器）
- [x] 螢幕旋轉、語言切換、深色模式切換後，EQ 狀態與目前頁面保留（2026-12-02 模擬器）
- [x] Presets 頁格狀版面時 Snackbar 與 FAB 位置正確（2026-12-02 模擬器）
- [x] 頁面導覽與返回鍵：三頁切換、Settings 子頁面返回（返回鍵與手勢）（2026-12-02 模擬器）

## 11. 多語言

- [ ] 九種語言（en、zh-TW、zh-CN、ja、ko、es、fr、de、pt-BR）：主要頁面、對話框、通知、浮動面板、小工具都沒有截斷或換行錯誤（德文、法文特別注意）
- [ ] 頻率與 dB 小數點依語系顯示（德、法、西、葡為逗號）
- [ ] Settings「App language」切換後畫面立即更新、狀態保留；Android 13+ 系統「應用程式語言」頁同步
- [ ] Android 8–12：App 內切換語言後，Activity、通知、小工具立即更新（浮動面板在服務重啟後更新，屬已知限制）
- [ ] 系統語言 zh-HK／zh-MO 顯示繁中、zh-SG 顯示簡中、不支援的語言（如義大利文）顯示英文

## 12. 無障礙

- [ ] TalkBack：EQ 頻段滑桿朗讀「頻率＋dB」，可用音量鍵或滑動調整
- [ ] TalkBack：預設選擇、通知按鈕、浮動面板按鈕都有名稱且可操作
- [ ] 所有可點擊元件至少 48 dp

## 13. App 相容性（每個 App 都要做，結果填入 `docs/testing/COMPATIBILITY.md`）

- [ ] 記錄 App 版本、是否送出 session 廣播（`logcat` 中的 OPEN／CLOSE）
- [ ] 全域模式是否生效（聽）
- [ ] 廣播後備是否生效（聽，`audio_flinger` 確認 ACTIVE）
- [ ] 至少三個 App：Spotify、YouTube Music、KKBOX（或其他）

## 14. 不支援與錯誤情況（有裝置時才測）

- [ ] 其他等化器或廠商音效搶走控制權 → 顯示失去控制；控制權恢復後自動重新套用
- [ ] API 26–27 裝置（沒有 DynamicsProcessing）→ 使用 Equalizer 引擎，進階卡片隱藏前級增益與限幅器
- [ ] 不支援 Equalizer 的裝置 → 顯示不支援，不崩潰
- [ ] 沒有「顯示在其他應用程式上層」設定頁的裝置（車機、客製 ROM）→ 顯示說明，不崩潰

## 15. 耳機校正、依輸出裝置記住 EQ、快速設定（2026-12-03 新增）

### 耳機校正（AutoEq）

- [ ] 全新安裝時 Settings → Audio「Headphone correction (AutoEq)」為關閉，主畫面沒有卡片；開啟後出現，關閉後卡片隱藏且校正停用（聽），重新開啟後原本匯入的檔案恢復
- [ ] 功能關閉時從其他 App 開啟 AutoEq 檔 → 對話框提示「將開啟耳機校正功能」，按匯入後設定開關變為開啟、卡片出現
- [ ] 卡片顯示「匯入於 日期 · 檔案日期 日期」（下載資料夾、Google Drive、下載通知各記錄是否有檔案日期）；九種語言的日期格式
- [ ] 「檢查更新」開啟 autoeq.app；重新下載同一檔案（檔名變成「(1)」）匯入 → 顯示「沒有更新」、聲音不變、卡片出現「再次確認：沒有更新」日期；校正開關若是關閉則維持關閉
- [ ] 匯入同一耳機但內容不同的檔案（可手動改一個數值）→ 顯示「已更新…前級增益 A → B。N 個濾波器改變。」；從其他 App 開啟時確認對話框先顯示同樣內容
- [ ] 匯入另一副耳機的檔案 → 「已將 A 換成 B」
- [ ] 未開啟「依輸出裝置記住 EQ」且由內建喇叭播放時，卡片顯示喇叭提示；接上耳機後提示消失
- [ ] 「到 autoeq.app 尋找檔案」開啟瀏覽器；沒有瀏覽器時複製網址並顯示 Toast
- [ ] 「匯入檔案」選擇 `ParametricEQ.txt` 與 `FixedBandEQ.txt`（下載資料夾、Google Drive）→ 卡片顯示檔名、濾波器數量、前級增益；聲音確實改變（聽）
- [ ] 錯誤檔案（圖片、空白文字檔、含不支援濾波器的檔案、超過 64 KB）→ 顯示原因與行號，不套用、不崩潰
- [ ] 校正開關、「取代」、「移除」立即反映在聲音（聽）；切換音效、拖曳頻段後校正仍在
- [ ] EQ 總開關關閉時校正一併旁路（聽）；聆聽測試期間校正停用、結束後恢復
- [ ] DynamicsProcessing：校正啟用前後，既有音效的聲音不變（只多了校正）；`audio_flinger` 中效果沒有重建
- [ ] Developer tools 強制 Equalizer 引擎 → 卡片顯示「校正只是近似」，校正疊加到頻段（聽）
- [ ] 瀏覽器下載完成通知「開啟」、檔案管理器「開啟方式」、分享選單 → 出現 SonicLibre 並顯示「要匯入耳機校正嗎？」，按「匯入」才套用、按取消不改變；App 已開在其他頁面時（`onNewIntent`）也正確
- [ ] `file://` 開啟被拒絕；`text/plain` 分享篩選是否讓 SonicLibre 出現在一般文字分享選單中造成干擾（記錄結果）
- [ ] 重開 App、重開機後校正保留

### 依輸出裝置記住 EQ

- [ ] Settings → Audio 開啟「Remember EQ for each output device」→ 摘要顯示「目前：」裝置；主畫面出現「輸出：」行；關閉後兩者消失
- [ ] 喇叭、有線耳機、USB 音訊、兩副不同藍牙耳機之間切換 → 各自的曲線、前級增益、音效、Bass Boost／Virtualizer、低音／高音／平衡、校正自動載入（聽）
- [ ] 第一次連接的新裝置沿用切換前的設定；之後的修改只屬於該裝置
- [ ] EQ 總開關、限幅器、頻段數、「Apply to」切換裝置後維持不變
- [ ] 路由切換後全域 session 0 效果仍生效（聽，`audio_flinger` 確認 ACTIVE）
- [ ] Android 12+ 藍牙裝置名稱不需權限即可讀到（記錄實際顯示的名稱）
- [ ] 通話（聽筒、藍牙 SCO）不會觸發切換
- [ ] 「Forget other devices」→ 確認後其他裝置的設定刪除，目前裝置保留；重開 App 後仍正確

### 快速設定（Quick Settings）

- [ ] 編輯快速設定可加入「Equalizer」，圖示正確（深淺色）
- [ ] 點擊開關 EQ，App、通知、浮動面板、小工具同步；副標題與通知、小工具的說法一致
- [ ] 服務停止時點擊 → 以 EQ 開啟狀態啟動服務；被系統拒絕時（Android 14+）改為開啟 App
- [ ] 鎖定畫面上點擊 → 要求解鎖後才開啟 App
- [ ] 長按開啟 SonicLibre
- [ ] 九種語言：卡片、匯入對話框、Settings、快速設定標籤沒有截斷
