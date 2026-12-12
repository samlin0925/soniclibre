# SonicLibre — 測試報告

0.2.0 發布前的測試結果。逐項執行、逐項更新；未執行的項目標示「未測試」及原因，不視為通過。「聽」代表必須實際聆聽確認，只看畫面、設定檔或 `dumpsys` 不算生效。

## 摘要（2026-12-05）

- 建置、Unit Test（232 項）、Lint 通過。
- R8（Release 縮減）版第一次在實機執行：啟動、保存、匯入匯出、耳機校正匯入、浮動面板、快速設定通過（以測試用套件名稱與 debug 金鑰簽章，**不是正式簽章的 APK**）。
- 新發現 3 個問題（第 3 節）：系統端切換 App 語言後設定頁的語言列偶爾不更新（**已修正並於實機驗證**）；程序被強制終止後服務沒有自動重建（未修正）；HyperOS 在藍牙裝置名稱前加上 `dontapplycevolume`（**已修正，Unit Test 驗證**，未以實際藍牙裝置驗證）。
- 聆聽（喇叭、Spotify）：聆聽測試的取消、「沒有差異」、重新測試，以及耳機校正與 EQ 總開關旁路都通過。
- 藍牙／有線／USB 切換（手邊沒有藍牙或有線耳機）、重開機、長時間運作、從已安裝的 0.1.0 升級都未測試。

## 測試環境

| 項目 | 內容 |
|---|---|
| App 版本 | 0.2.0（versionCode 2），commit `c7cb2d4`；語言列修正（第 3 節問題 1，`e6b1b17`）與藍牙名稱修正（問題 3）為其後的變更 |
| minSdk／targetSdk | 26／37 |
| 工具鏈 | AGP 9.5.3、Kotlin 2.5.0、Gradle 9.9.3 |
| 開發機 | Windows 10 Pro 19045 |
| 實機 | Xiaomi 14T Pro（2407FPN8EG，Android 16／API 36，HyperOS），三鍵導覽、直式、內建喇叭；無線偵錯 |
| 模擬器 | `SonicLibre_Phone`（API 36），最後一次使用 2026-12-02（第 8 節） |

## 1. 建置與靜態檢查（2026-12-05）

| 檢查 | 命令 | 結果 |
|---|---|---|
| 建置、Unit Test、Lint | `.\gradlew.bat assembleDebug assembleRelease test lint --continue` | ✅ BUILD SUCCESSFUL（增量建置）；`testDebugUnitTest` 230 項通過、0 失敗；Lint No issues found |
| 藍牙名稱修正後 | `.\gradlew.bat assembleDebug test lint --continue` | ✅ BUILD SUCCESSFUL；232 項通過、0 失敗；Lint 0 問題（未重建 Release） |
| 合併後 Manifest 權限（Release） | 檢查 `app/build/intermediates/merged_manifest/release/` | ✅ 沒有 `INTERNET`；與 0.1.0 相同（見下表） |
| APK 大小 | `app/build/outputs/apk/` | Release（未簽章）2,226,173 bytes（約 2.1 MB）；Debug 16,311,998 bytes |
| 無警告的完整建置（`clean build --warning-mode all`） | — | 本次未執行；最後一次 2026-12-01（0.1.0） |
| 依賴清單與授權檢查（`checkLicense`） | — | 本次未在本機執行；0.2.0 沒有新增依賴 |

### Release 版合併後 Manifest 的權限

| 權限 | 用途 |
|---|---|
| `MODIFY_AUDIO_SETTINGS` | 建立 AudioEffect |
| `FOREGROUND_SERVICE`、`FOREGROUND_SERVICE_SPECIAL_USE` | 前景服務（`specialUse`） |
| `POST_NOTIFICATIONS` | 控制通知（Android 13+） |
| `SYSTEM_ALERT_WINDOW` | 浮動面板 |
| `RECEIVE_BOOT_COMPLETED` | 開機自動啟動 |
| `com.soniclibre.app.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` | AndroidX Core 自動加入的 App 內部簽章權限，不是使用者權限 |

## 2. 實機測試（2026-12-05，Xiaomi 14T Pro）

以 ADB 操作，用畫面內容、`dumpsys` 與匯出檔確認；**本次沒有任何聆聽確認**。

### R8 版（Release 建置設定）

方法：以同一 commit 的原始碼副本加上 `applicationIdSuffix = ".r8test"` 建置 Release，用 debug 金鑰簽章後安裝，測完解除安裝。R8 與資源縮減設定和正式版相同；簽章與套件名稱不同。

| 項目 | 結果 |
|---|---|
| 首次啟動 | ✅ 前景服務與通知出現，顯示「已套用到所有音訊 · 未確認」（通知權限以 ADB 授予） |
| 調整頻段、儲存自訂音效（中英混合名稱） | ✅ |
| 匯出自訂音效到「下載」 | ✅ JSON 內容正確（`schemaVersion` 1、Hz／dB 點、名稱保留） |
| 匯入剛匯出的檔案（名稱衝突，保留兩者） | ✅ 新增 1 |
| 耳機校正：開啟功能、從檔案選擇器匯入 `ParametricEQ.txt` | ✅ 濾波器數、前級增益、匯入日期、檔案日期正確顯示 |
| 耳機校正：匯入內容不同的同名檔 | ✅ 日文、繁中的「已更新」訊息正確，兩句之間沒有多餘空格 |
| 強制停止後重開 | ✅ 淺色主題、EQ 曲線、自訂音效、耳機校正、輸出裝置保留；session 0 重新掛上 DynamicsProcessing、Bass Boost、Virtualizer |
| 浮動面板（顯示在上層權限以 ADB 授予） | ✅ 按鈕出現、展開、「調整（dB）」顯示前級增益與頻段、拖到移除區關閉，通知按鈕變為「顯示面板」 |
| 「已連線的 App 與相容性」頁 | ✅ 內容正常 |
| 快速設定開關 | ✅ 服務停止時點擊可啟動前景服務；測後移除，原有快速設定排列不變 |
| 系統端切換 App 語言（zh-TW、ja、ko、de） | 介面文字 ✅；設定頁語言列修正前 ❌，修正後 ✅（第 3 節問題 1） |
| 當機紀錄 | ✅ logcat crash buffer 沒有本 App 的紀錄 |
| 聆聽測試、桌面小工具、About 頁、App 內語言選單 | 未測試（R8 版本次沒有執行） |

### Debug 版（0.2.0-debug）

測前備份 `files/datastore`，測後還原並比對雜湊值一致。

| 項目 | 結果 |
|---|---|
| 以 `run-as … kill -9` 終止程序（模擬系統終止） | ❌ 超過 2 分鐘沒有重建服務，session 0 的 SonicLibre 效果消失；沒有當機。重開 App 後恢復（第 3 節問題 2） |
| Settings 關閉「在背景執行」→ 強制停止 → 重開 | ✅ 沒有自動啟動，主畫面顯示「已停止」與「啟動」 |
| 重新開啟開關 | ✅ 服務啟動 |
| 匯入超過 1 MB 的檔案、非音效設定的 JSON | ✅ 各顯示原因，不崩潰 |
| 匯入有效檔案；名稱衝突選「略過」「取代」 | ✅ 摘要分別為新增 1、略過 1、取代 1 |

### Debug 版：聆聽與從其他 App 開啟（喇叭，Spotify 播放）

使用者聆聽並操作對話框；狀態以畫面、`dumpsys media.audio_flinger`、DataStore 檔案確認。

| 項目 | 結果 |
|---|---|
| 聆聽測試中途取消（EQ 為「搖滾」） | ✅ **聽**得出低頻交替；取消後仍為搖滾、數值不變，session 0 效果未重建，狀態仍為「未確認」 |
| 答「沒有差異」 | ✅ session 0 的 SonicLibre 效果全部釋放，改由 Spotify 的 session（825）掛上 DynamicsProcessing／Bass Boost／Virtualizer；`global_verdict_heard=false` 與 FINGERPRINT 已保存；設定頁「套用到」顯示已改用支援連線的 App |
| Settings 重新測試、未作答就關閉 | ✅ 維持「沒有差異」，效果仍在 App session，session 0 沒有 SonicLibre 效果 |
| 重新測試並答「有差異」 | ✅ **聽**得出；效果回到 session 0，App session 的效果釋放（沒有重複處理）；`global_verdict_heard=true` |
| 耳機校正改變聲音（自製檔案：250 Hz 低架 −10 dB、2 kHz 高架 −15 dB） | ✅ **聽**：匯入後明顯變悶；卡片開關即時切換；切換時 DynamicsProcessing 未重建（Effect ID 不變） |
| EQ 總開關旁路校正 | ✅ **聽**：關閉時悶的聲音消失，開啟後恢復 |
| 檔案管理「開啟方式」→ SonicLibre | ✅ 開啟 App 並顯示確認框與比對（換成其他耳機）；取消後保留原校正；task 中只有一個 MainActivity |
| 檔案管理「分享」→ SonicLibre → 匯入 | ✅ 取代為 Test Phones，`eq_state.json` 記錄檔名 |
| 鎖定畫面點快捷開關 | ✅ 使用者確認正常（未記錄是直接切換還是要求解鎖） |
| 藍牙名稱修正版覆蓋安裝 | ✅ 讀取已存設定正常，服務與 session 0 效果恢復 |

## 3. 本次發現的問題

| # | 嚴重度 | 問題 | 狀態 |
|---|---|---|---|
| 1 | Minor | 從系統端（以 `cmd locale set-app-locales` 模擬系統「應用程式語言」）切換語言時，介面已更新，但 Settings「應用程式語言」列偶爾仍顯示前一個語言，重啟程序才正確。原因：Android 16 上 `Application.onConfigurationChanged` 執行當下，`LocaleManager.applicationLocales` 偶爾仍回傳舊值（以暫時的記錄在實機重現），App 只讀一次便保留舊值 | ✅ 已修正：callback 結束後再讀一次，設定頁恢復時也重讀。修正後實機驗證語言列全部正確：R8 版前景切換 16 次；Debug 版前景 10 次、背景 2 次、App 內選單 1 次 |
| 2 | 待確認（可能 Major） | 程序以 `kill -9` 終止後，`START_STICKY` 服務在 HyperOS 上超過 2 分鐘沒有重建，EQ 失效且沒有通知。這是人為終止，不等同系統回收；未確認是否與「自啟動」權限有關 | 未修正；需以允許自啟動、系統自然回收的情況再測 |

| 3 | Minor | HyperOS 回報的藍牙裝置 `productName` 前面多了 `dontapplycevolume`（`dumpsys audio` 的裝置名稱也是如此；藍牙堆疊中的名稱正常），例如「dontapplycevolumeApplePie Rocket-3636」，會顯示在設定頁「目前：」與校正卡片，且已存入 `output_profiles.json` | ✅ 已修正：`cleanOutputName`（domain）去除此前綴，偵測與讀取已存資料時都套用，舊資料仍對應同一裝置；Unit Test 2 項。**未以實際藍牙裝置驗證**（裝置不在身邊） |

另外，系統的程序結束紀錄（`dumpsys activity exit-info`）顯示 HyperOS 曾在 2026-12-04 23:08 以「一鍵清理」（`OneKeyClean`）終止當時重要性為 125（有前景服務等級）的 Debug 版程序；之後服務是否重建沒有紀錄。

## 4. 各功能測試狀態總表

「✅ 實機」都是在 Xiaomi 14T Pro 上，附日期；除非註明「聽」，不代表聲音效果已確認。2026-12-04 以前的結果是當時版本（Debug），之後沒有全部重測。

### 0.2.0 新功能

| 功能 | 已測 | 未測試 |
|---|---|---|
| 耳機校正（AutoEq） | ✅ 實機 12-04：功能開關、從分享匯入並自動開啟、檔案日期、沒有更新／已更新／換耳機、錯誤檔案（空白、不支援濾波器、超過 64 KB）、移除、`file://` 忽略、開關時效果不重建、開啟 autoeq.app、喇叭提示。✅ 12-05 R8：匯入、已更新、保存。✅ 12-05 **聽**（喇叭）：改變聲音、開關、EQ 總開關旁路；檔案管理「開啟方式」、分享選單 | 聆聽測試期間停用與恢復；Equalizer 引擎的近似校正；Google Drive；瀏覽器下載通知「開啟」；重開機後保留 |
| 依輸出裝置記住 EQ | ✅ 實機 12-04、12-05：開啟後顯示「目前：內建喇叭」與「輸出：」行；12-05 發現並修正藍牙名稱前綴（問題 3） | 藍牙／有線／USB 切換與自動載入（**聽**）、切換後全域效果、修正後的藍牙名稱、新裝置沿用設定、通話不切換、「忘記其他裝置」（手邊沒有藍牙或有線耳機） |
| 快速設定開關 | ✅ 實機 12-04（Debug）：圖示（深色）、開關與 App／通知同步、副標題、停止時啟動服務、長按開啟 App。✅ 12-05 R8：停止時啟動服務。✅ 12-05 鎖定畫面點擊 | 淺色主題圖示、重開機後 |

### 0.1.0 起的功能

| 類別 | 狀態 | 已測 | 未測試 |
|---|---|---|---|
| 儀器測試 | ✅ | 12-02 實機 11 項全過（AudioEffect 能力查詢 6 項、DataStore、Compose 對話框） | 0.2.0 程式未重跑 |
| 全域優先 | ✅ | 12-01 實機：啟動即掛 session 0、不需暫停再播放、App session 不重複處理、「套用到」切換、模擬不支援時退回、通知文字與浮動按鈕顏色 | 全域 `NotEnabled`／`NoControl`／`Failed`（無法觸發） |
| 聆聽測試 | ✅ | 12-01 實機（聽，Spotify）：聽得出差異、答「有」後狀態更新；「Check」按鈕開啟對話框。12-05（聽）：取消後還原、答「沒有」改用 App Session、重新測試未作答維持原答案、再答「有」回到全域 | 重開機後保留答案；系統更新後答案失效（僅 Unit Test） |
| EQ 引擎 | 部分 | 11-29～30 實機：兩引擎切換、5／10 段、釋放與重建 | **聽**：前級增益、限幅器、Bass Boost／Virtualizer、內建預設微調 |
| 廣播後備 | 部分 | 11-29 聽（Spotify）；12-01 session 掛載與切換 | 目前版本的多 App 同時播放、切歌、暫停、關閉 |
| 背景服務 | 部分 | 前景服務、通知按鈕、背景接收廣播（11-30、12-01）；停止狀態保存（12-05） | 鎖屏／切換 App 30 分鐘、2 小時長時間；系統自然回收後重建（問題 2） |
| 浮動面板 | 部分 | 授權、拖曳、吸附、展開、進階頻段（11-30）；拖曳移除與還原位置（12-01、12-05） | 旋轉、橫式、手勢導覽、撤銷權限、移除時震動 |
| 桌面小工具 | 部分 | 11-30 HyperOS：放置、同步、停止時啟動、App 更新後 | 重開機後、Android 11 以下、平板與車機桌面 |
| 開機自動啟動、省電引導 | ⏳ | — | 全部（需重開機） |
| 資料保存與匯入匯出 | 部分 | 12-05：重開後保存、匯出、匯入（保留兩者／略過／取代）、超大與錯誤檔案 | 重開機後保存；Google Drive；跨裝置（不同頻段數）；自訂音效重新命名／更新／刪除復原；200% 字體對話框 |
| R8 版 | 部分 | 12-05（第 2 節） | **正式簽章的 APK**；從已安裝的 0.1.0 Release 升級後資料保留（手機上有 0.1.0，憑證指紋與 README 一致，本次未更動） |
| 多語言 | 部分 | 11-30 九種語言主要頁面、通知、小工具；12-05 部分頁面（zh-TW、ja） | 對話框與浮動面板逐語言、0.2.0 新字串九種語言排版、Android 8–12 切換（母語校對不安排） |
| UI 版面 | ✅ 模擬器 | 12-02（第 8 節，0.2.0 新卡片之前） | 真正的分割畫面、顯示大小、0.2.0 新卡片在橫式／平板／車機 |
| 無障礙 | ⏳ | — | TalkBack |
| App 相容性 | 部分 | Spotify（11-29、12-01）、YouTube（11-29） | YouTube Music、KKBOX（09 要求至少三個串流 App） |

## 5. 裝置矩陣

| 裝置 | Android | EQ 引擎 | 頻段 | BassBoost／Virtualizer | 全域音效 | 狀態 |
|---|---|---|---|---|---|---|
| Xiaomi 14T Pro（HyperOS 3.0） | 16（API 36） | DynamicsProcessing（Equalizer 也可用） | DynamicsProcessing 5／10 段；Equalizer 5 段（60／230／910／3600／14000 Hz，±15 dB，以 1 dB 儲存） | 皆支援 | ✅ Supported（11-29、12-01 聆聽確認） | 已測（喇叭；藍牙、有線未測） |
| Pixel、Samsung 等其他廠牌 | — | — | — | — | — | **未測試**：沒有裝置 |
| 平板 | — | — | — | — | — | **未測試**：沒有裝置 |
| 一般 Android 車機 | — | — | — | — | — | **未測試**：沒有裝置 |
| Android 8–11（含沒有 DynamicsProcessing 的 8.x） | — | — | — | — | — | **未測試**：沒有裝置 |

## 6. Unit Test 覆蓋率（2026-12-01，之後未重算）

命令：`.\gradlew.bat createDebugUnitTestCoverageReport`（AGP 內建 JaCoCo，debug buildType 設 `enableUnitTestCoverage = true`，不需要新增 plugin）。報告：`app/build/reports/coverage/test/debug/index.html`。

結果：Unit Test **182 項通過、0 失敗**（原 155 項，新增 27 項 ViewModel 測試）。

### 純邏輯與可用 Fake 測試的類別（目標 80%）

| 範圍 | 行覆蓋率 | 分支覆蓋率 |
|---|---|---|
| `domain/model`（全部純邏輯） | 97.3%（472／485） | — |
| `data/PresetJson.kt` | 96.7% | 59／68 |
| `data/StoredModels.kt` | 100% | 23／26 |
| `data/InMemoryPresetRepository.kt` | 88.9% | 2／2 |
| `ui/format`、`ui/adaptive`、`overlay/DismissTarget.kt` | 100% | 100% |
| `ui/listening/ListeningTestViewModel.kt` | 96.4% | 22／22 |
| `ui/equalizer/EqualizerViewModel.kt` | 86.8% | 17／18 |
| `ui/presets/PresetsViewModel.kt` | 100% | 7／8 |

✅ 都達到 80% 以上。全專案行覆蓋率 19.0%，其餘主要是 Compose 畫面與 Android 框架類別。

### 新增的 ViewModel 測試

- 依賴：`kotlinx-coroutines-test` 1.9.0（`testImplementation`，Apache 2.0，09 列為主要測試框架），版本與 App 解析出的 coroutines 相同；`app/lint.xml` 只對這個依賴忽略 `NewerVersionAvailable`。
- 測試輔助：`FakeAudioEffectsRepository`（記錄所有呼叫）、`MainDispatcherRule`；PresetRepository 使用既有的 `InMemoryPresetRepository`。
- 為了讓 EqualizerViewModel 不需要 Context 就能測試，建構參數從 `EqualizerServiceLauncher` 改成啟動服務的函式（`launchService: () -> Unit`）；Factory 傳入 `serviceLauncher.start()`，App 行為不變。
- 涵蓋內容：
  - ListeningTestViewModel：服務停止、只用 App Session 時無法測試；全域模式直接 Ready；先忘掉「沒有差異」再等待全域生效、3 秒逾時；8 個階段交替並在結束、取消、失去全域時還原設定；作答；未作答就關閉時還原「沒有差異」。
  - EqualizerViewModel：拖曳時立即顯示且寫入效果、不重複寫入相同數值、放開時寫入最終值；重設／換頻段數／選預設時捨棄拖曳中的數值；儲存目前曲線為自訂預設並選取；`canAdjust` 判定。
  - PresetsViewModel：內建／自訂分組與選取狀態、沒有頻段時不能儲存、以目前 EQ 更新、重新命名、刪除與復原。

### 未納入 Unit Test 的類別（原因）

| 類別 | 原因 | 改由 |
|---|---|---|
| `audio/AudioEffectController`（478 行）、各 Engine | 直接建立 `AudioEffect`、使用 Context／AudioManager，JVM 上無法執行 | 儀器測試（AudioEffect 能力查詢）與實機聆聽；判定邏輯已抽到 `domain/model` 並有測試 |
| `ui/settings/PresetBackupViewModel` | 依賴 `android.net.Uri` 與 `PresetFiles`（ContentResolver）；JSON 解析與匯入規劃已由 `PresetJson`、`PresetImport` 測試 | 實機手動測試（`docs/testing/MANUAL_TEST_CHECKLIST.md`） |
| `ui/settings/SettingsViewModel` | 只轉呼叫 Repository 與 Android 類別（OverlayPermission、PowerSettings、AppLocales，都需要 Context），自己的邏輯只有浮動面板權限判斷、語言切換是否要重建 Activity（依 `Build.VERSION`） | 實機手動測試 |
| DataStore Repository／Store | 需要 Android 檔案系統與 DataStore 執行環境；序列化模型已由 `StoredModelsTest` 測試 | 儀器測試（09 列為 Instrumented Test） |
| Compose 畫面、服務、通知、小工具、浮動面板 | Android UI 與系統服務 | Compose UI Test（儀器測試）與實機手動測試 |

## 7. 例外處理與資源釋放（2026-12-01，程式碼審查）

方法：逐一閱讀 `audio/`、`service/`、`overlay/`、`widget/`、`data/`、`locale/`、`debug/` 的程式碼，檢查例外處理、資源釋放與生命週期。修正後執行 `.\gradlew.bat assembleDebug assembleRelease test lint`：✅ 成功，Unit Test 182 項通過，Lint 0 問題。當時修正的路徑沒有實機測試；之後的實機結果見第 2、4 節。

### 確認沒有問題的部分

| 範圍 | 確認內容 |
|---|---|
| AudioEffect（`AudioEffectController`、兩個 Engine） | 所有效果呼叫在單一執行緒，經 `runEffectCall` 捕捉 `RuntimeException`，失敗只影響該 session；全域失敗時退回 App Session；釋放時移除 control listener，每個 `release()` 都有 `runCatching`；listener 會忽略已釋放或已替換的效果；`deactivate()` 釋放所有 session 與全域效果；Equalizer 探測用的暫時效果在 `finally` 釋放；能力讀取失敗時釋放剛建立的效果；BassBoost／Virtualizer 不支援強度時立即釋放 |
| Session receiver | 在服務中註冊、`onDestroy` 取消註冊（`runCatching`）；無效 session ID 由 `SessionRegistry` 忽略 |
| 前景服務 | `onDestroy` 依序取消 coroutine、移除浮動面板、取消註冊 receiver、釋放效果、移除通知；Launcher 捕捉 `ForegroundServiceStartNotAllowedException` |
| 浮動面板 | `addView` 失敗時把 OverlayOwner 設為 DESTROYED 再丟出，由服務捕捉並重新檢查權限；`removeViewImmediate`／`updateViewLayout` 都有 `runCatching`；移除時清除 ViewModel；移除區視窗加入失敗不影響拖曳 |
| Receiver（開機、小工具） | `goAsync()` 一律在 `finally` 呼叫 `finish()`；載入預設有 3 秒逾時；小工具更新捕捉桌面程式終止造成的例外；不支援小工具的裝置（`FEATURE_APP_WIDGETS`）直接略過 |
| DataStore | 五個檔案都有 `ReplaceFileCorruptionHandler`；讀取捕捉 `IOException` 並使用預設值；寫入捕捉 `IOException`；JSON 無法解析時轉為 `CorruptionException` |
| 預設檔案（SAF） | 讀取上限 1 MB＋1 byte，不會耗盡記憶體；串流都用 `use` 關閉；捕捉 `IOException`、`SecurityException` |

### 發現的問題

| 嚴重度 | 問題 | 處理 |
|---|---|---|
| Major | 系統在背景重新建立 START_STICKY 服務時，Android 12+ 可能拒絕 `startForeground`（`ForegroundServiceStartNotAllowedException`），`onCreate` 沒有捕捉，造成背景崩潰；接著 `onDestroy` 存取未初始化的 `floatingPanel` 會再崩潰一次 | ✅ 已修正：捕捉後 `stopSelf()`，`onStartCommand` 回傳 `START_NOT_STICKY`，`onDestroy`／`onConfigurationChanged` 不處理未完成的初始化。不改變使用者「執行中」的選擇，下次開啟 App 會再啟動。**未實機測試**（無法穩定讓系統終止並重建服務） |
| Minor | EQ 設定存檔失敗時仍被記為已儲存，設定沒有再改變就不會重試；被新變更取消的存檔也會被記成失敗並寫警告 | ✅ 已修正：只在成功時更新；取消時不記錄 |
| Minor | 匯出使用 `"wt"` 模式；少數 DocumentsProvider 不支援時會失敗 | 不會崩潰，會顯示「匯出失敗」。待實機用 Google Drive 等驗證 |
| Minor | Session 廣播 receiver 必須 exported，任何 App 都能送出假的 session 廣播，最多占用 8 個 session 並淘汰較早的 | Android 音效 session 協定本身的限制（其他 EQ App 也一樣）；只影響後備模式，不會崩潰。記錄為已知事項 |
| Minor（只有 debug） | 測試訊號 `AudioTrack.write` 失敗時寫入執行緒結束，但狀態仍是「播放中」，要先按停止才能重新播放 | Release 版不包含，不修正 |
| — | `DataStoreSettingsRepository` 在主執行緒用 `runBlocking` 讀第一筆設定 | 刻意的設計（避免第一個畫面閃出預設主題，檔案很小），維持現狀 |

## 8. UI（模擬器）

2026-12-02 在模擬器 `SonicLibre_Phone`（API 36）以 Debug 版檢查，尺寸以 `wm size`／`wm density` 切換（只在模擬器），測後已還原。截圖只留在本機，沒有加入版本控制。

| 項目 | 結果 |
|---|---|
| 手機直式 | ✅ 10 段頻段在畫面內，不需水平捲動；頁面需垂直捲動才看到整排推桿 |
| 手機橫式 | ✅ Navigation Rail＋雙欄，10 段推桿不需捲動即可完整操作；旋轉後 EQ 數值保留 |
| 平板 1600×2560／2560×1600（320 dpi） | ✅ 直式單欄＋Rail，橫式雙欄 |
| 車機 1024×600（160）、1280×720（160）、1920×720（240） | ✅ Rail＋雙欄，推桿不需捲動。原本「1920×720 推桿在首屏以下」的已知問題已確認解決 |
| 頻段推桿：從軌道（非推桿頭）上下滑 | ✅ 頁面捲動，數值不變 |
| 頻段推桿：從推桿頭拖曳 | ✅ 相對移動，拖 150 px 得 +6.9 dB（預期約 +7） |
| 復原 Snackbar | ✅ 點「Undo」後數值回到拖曳前。Snackbar 顯示 4 秒，超過後點擊無效（預期） |
| 字體 100%／130%／200% | ✅（修正後）見下方問題 2～4 |
| 深色模式（系統切換） | ✅ 立即更新 |
| 導覽：Equalizer／Presets／Settings、返回鍵 | ✅ 返回鍵從 Settings 回到 Equalizer，捲動位置保留 |

檢查中發現並修正的問題：

| 嚴重度 | 問題 | 處理 |
|---|---|---|
| Major | 增益標籤換行（例如窄欄中的「+1.0 dB」）會把該欄推桿往下推並縮短：+1 dB 的推桿頭看起來比 0 dB 還低；拖曳中版面移動，手指拖 150 px 只得到 +1 dB | ✅ 增益標籤固定兩行高度、靠下對齊 |
| Minor | 字體 200% 時增益與頻率標籤在數字中間斷行或被截斷（「+6」「12／5」「kH」） | ✅ 每欄最小寬度依目前字體量測最寬的單字；放不下時頻段列水平捲動（130% 約可見 8 段，200% 約 5 段） |
| Minor | 字體 130% 起增益標籤第二行（dB）下緣被切掉：Android 14+ 字體非線性縮放，`(16 sp × 2)` 換算後小於兩倍的 16 sp | ✅ 先換算單行高度再乘以 2 |
| Minor | 字體 200% 時音效按鈕只顯示「Flat」，「（modified）」被裁掉且沒有省略號 | ✅ 最多兩行、置中、超出時顯示省略號 |
| Cosmetic | 相鄰的增益標籤黏在一起（「0.0 dB0.0 dB」） | ✅ 標籤左右各留 1 dp |
| Minor | 頻段列水平捲動時，從推桿頭開始的水平滑動被推桿吃掉，列不捲動、數值也不變 | ✅ 推桿頭的手勢超過垂直觸控門檻才接手，水平滑動交給頻段列 |
| Minor | 上一項修正後推桿頭落後手指一個觸控門檻（約 8 dp） | ✅ 跨過門檻時以按下點起算的總位移計算；拖 210 px 得 +9.5 dB，推桿頭停在手指位置 |

2026-12-02 第二輪（同一模擬器）：

| 項目 | 結果 |
|---|---|
| App 內主題切換（設定 → 主題：淺色／深色／跟隨系統） | ✅ 立即切換。第一次點「深色」沒反應，是模擬器剛開機高負載（同時出現 System UI 無回應）漏掉點擊，重試正常 |
| 設定子頁面（已連接的 App 與相容性）返回鍵／返回手勢 | ✅ 回到設定頁，捲動位置保留 |
| 語言切換（`cmd locale set-app-locales … zh-TW`） | ✅ 畫面立即變繁中，目前頁面、捲動位置與 EQ 數值保留 |
| 平板 2560×1600 音效頁格狀版面 | ✅ 4 欄；儲存自訂音效（鍵盤出現時 FAB 移到鍵盤上方）、刪除後 Snackbar 置中在 FAB 左側，不重疊 |
| 分割畫面寬度（以 `wm size 600x2400`、約 230 dp 模擬，非真正的分割畫面） | ✅（修正後）一次顯示 5 段；從軌道或推桿頭水平滑動都會捲動頻段列，上下拖曳推桿頭調整數值 |

尚未檢查：真正的分割畫面（adb 在模擬器開分割畫面不可靠）、顯示大小、對話框在大字體下捲動。

2026-11-30 以前在實機確認過的 UI 項目：四頁導覽、EQ 拖曳、深淺色、字體 200%、九種語言主要頁面截圖。2026-11-30 在實機上用 `wm size` 看過平板 2560×1600／1600×2560 與車機 1920×720／1280×720 的 Navigation Rail 和雙欄版面，之後才發現會打亂 HyperOS 桌面，所以不再使用這個方法。

## 9. 未解決問題

| 嚴重度 | 問題 | 來源 |
|---|---|---|
| 待確認 | 程序被 `kill -9` 終止後服務沒有重建 | 第 3 節問題 2 |
| 已修正 | MainActivity 原為 standard 啟動模式，其他 App 以 `VIEW`／`SEND` 開啟檔案時會疊加新實例；2026-12-12 改為 `singleTop`（`d044a97`），實機連送 3 次分享，task 只有 1 個實例 | 12-04 實機 |
| Minor | 車機矮螢幕版面（2026-12-01 已改，模擬器通過） | 待車機實機確認 |
| Minor | 德文 Navigation Rail「Einstellungen」貼齊左緣，可能被裁切 | 待決定是否改用較短用詞 |
| Minor | 匯出用的 `"wt"` 模式在少數 DocumentsProvider 可能失敗（不會崩潰） | 第 7 節 |
| Minor | 假的 session 廣播可以占用 session（Android 協定限制） | 第 7 節 |

## 10. 發布前風險

1. **全域音效依裝置而異**：只在一台小米手機上確認過。
2. **背景存活**：各廠商的省電限制可能讓服務被終止（見第 3 節問題 2）；省電引導頁面沒有在任何廠牌上驗證。
3. **正式 APK 與升級**：R8 版已初步通過，但正式簽章的 0.2.0 APK 尚未安裝過，0.1.0 → 0.2.0 升級也未測。
4. **0.2.0 新功能未聆聽**：校正與依輸出裝置切換是否真的改變聲音沒有確認。
5. **翻譯**：英文以外由 AI 翻譯；因預算考量不安排母語校對（2026-12-05 決定），可能有用詞不自然之處。
6. **Virtualizer 已 deprecated（API 35+）**：決定保留；未來 Android 版本可能移除。
7. **商店政策**：`SYSTEM_ALERT_WINDOW` 與 `FOREGROUND_SERVICE_SPECIAL_USE` 上架時需要說明用途。
