# SonicLibre — 測試報告

階段 10（`prompts/09_TESTING_QA.md`）的測試結果。逐項執行、逐項更新；未執行的項目標示「未測試」及原因，不視為通過。

## 測試環境

| 項目 | 內容 |
|---|---|
| App 版本 | 0.1.0（versionCode 1） |
| minSdk／targetSdk | 26／37 |
| 工具鏈 | AGP 9.5.3、Kotlin 2.4.21、Gradle 9.9.3 |
| 開發機 | Windows 10 Pro 19045 |
| 實機 | 2026-11-30 檢查過的實機：Xiaomi 14T Pro（2407FPN8EG，Android 16／API 36，HyperOS）；2026-12-01 沒有接上實機 |
| 模擬器 | 未安裝 Android Emulator 套件，SDK 只有空的 `android-37.0/google_apis_playstore` 目錄，目前無法使用 |

## 1. 建置與靜態檢查（2026-12-01）

| 檢查 | 命令 | 結果 |
|---|---|---|
| 完整建置 | `.\gradlew.bat clean build --warning-mode all` | ✅ BUILD SUCCESSFUL（4 分 19 秒） |
| Kotlin 編譯警告 | 同上（搜尋 build log 中的 `w:`） | ✅ 0 個警告 |
| Gradle 棄用警告 | 同上（`--warning-mode all`） | ✅ 0 個警告 |
| Android Lint | 同上（`lint-results-debug.txt`；`checkReleaseBuilds = true`、`abortOnError = true`） | ✅ No issues found |
| Unit Test | 同上（`testDebugUnitTest`） | ✅ 155 項通過、0 失敗 |
| 合併後 Manifest 權限 | 檢查 `app/build/intermediates/merged_manifest*/{debug,release}` | ✅ 沒有 `INTERNET`，也沒有第三方函式庫加入的權限（見下方） |
| 依賴 | `.\gradlew.bat :app:dependencies --configuration releaseRuntimeClasspath` | ✅ 沒有 Google Play Services、Firebase、分析或網路函式庫（見下方） |
| R8 與 kotlinx.serialization | 檢查 `app/build/outputs/mapping/release/mapping.txt` | ✅ 6 個 `@Serializable` 類別的 `$$serializer` 都還在；Release 版實際讀寫未測試（需要裝置） |
| APK 大小 | `app/build/outputs/apk/` | Release（R8＋資源縮減，未簽署）2,081,489 bytes（約 2.0 MB）；Debug 15,208,951 bytes（約 14.5 MB） |

### Release 版合併後 Manifest 的權限

| 權限 | 用途 |
|---|---|
| `MODIFY_AUDIO_SETTINGS` | 建立 AudioEffect |
| `FOREGROUND_SERVICE`、`FOREGROUND_SERVICE_SPECIAL_USE` | 前景服務（`specialUse`） |
| `POST_NOTIFICATIONS` | 控制通知（Android 13+） |
| `SYSTEM_ALERT_WINDOW` | 浮動面板 |
| `RECEIVE_BOOT_COMPLETED` | 開機自動啟動 |
| `com.soniclibre.app.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` | AndroidX Core 自動加入的 App 內部簽章權限，用於未匯出的動態 receiver，不是使用者權限 |

### Release runtime 依賴

- 直接依賴：kotlin-stdlib、core-ktx、activity-compose、lifecycle-runtime-compose、lifecycle-viewmodel-compose、navigation-compose、datastore-preferences、kotlinx-serialization-json、Compose BOM（ui、ui-graphics、ui-tooling-preview、material3）。
- 遞移依賴共 129 個 artifact，group 只有 `androidx.*`、`org.jetbrains.*`、`org.jspecify`、`com.squareup.okio`（DataStore 使用）、`com.google.guava:listenablefuture:1.0`（AndroidX 使用的空介面 artifact）。
- `ui-tooling-preview` 在 release classpath 中：只有 `@Preview` 註解，R8 會移除未使用的類別，影響很小，維持現狀。
- 授權記錄：Okio、listenablefuture 都是 Apache 2.0，階段 11 列入 NOTICE（已在 TASKS.md）。

## 2. Unit Test 覆蓋率（2026-12-01）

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
| `ui/settings/PresetBackupViewModel` | 依賴 `android.net.Uri` 與 `PresetFiles`（ContentResolver）；JSON 解析與匯入規劃已由 `PresetJson`、`PresetImport` 測試 | 實機手動測試（TASKS.md「未測試」階段 7 B） |
| `ui/settings/SettingsViewModel` | 只轉呼叫 Repository 與 Android 類別（OverlayPermission、PowerSettings、AppLocales，都需要 Context），自己的邏輯只有浮動面板權限判斷、語言切換是否要重建 Activity（依 `Build.VERSION`） | 實機手動測試 |
| DataStore Repository／Store | 需要 Android 檔案系統與 DataStore 執行環境；序列化模型已由 `StoredModelsTest` 測試 | 儀器測試（09 列為 Instrumented Test） |
| Compose 畫面、服務、通知、小工具、浮動面板 | Android UI 與系統服務 | Compose UI Test（儀器測試）與實機手動測試 |

## 3. 例外處理與資源釋放（2026-12-01，程式碼審查）

方法：逐一閱讀 `audio/`、`service/`、`overlay/`、`widget/`、`data/`、`locale/`、`debug/` 的程式碼，檢查例外處理、資源釋放與生命週期。修正後執行 `.\gradlew.bat assembleDebug assembleRelease test lint`：✅ 成功，Unit Test 182 項通過，Lint 0 問題。修正的路徑**未實機測試**（見「未測試」）。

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
| Minor | 匯出使用 `"wt"` 模式；少數 DocumentsProvider 不支援時會失敗 | 不會崩潰，會顯示「匯出失敗」。記錄到 TASKS.md，待實機用 Google Drive 等驗證 |
| Minor | Session 廣播 receiver 必須 exported，任何 App 都能送出假的 session 廣播，最多占用 8 個 session 並淘汰較早的 | Android 音效 session 協定本身的限制（其他 EQ App 也一樣）；只影響後備模式，不會崩潰。記錄為已知事項 |
| Minor（只有 debug） | 測試訊號 `AudioTrack.write` 失敗時寫入執行緒結束，但狀態仍是「播放中」，要先按停止才能重新播放 | Release 版不包含，不修正 |
| — | `DataStoreSettingsRepository` 在主執行緒用 `runBlocking` 讀第一筆設定 | 刻意的設計（避免第一個畫面閃出預設主題，檔案很小），維持現狀 |
