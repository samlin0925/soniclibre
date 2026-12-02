# SonicLibre — 測試報告

階段 10（`.ai/prompts/09_TESTING_QA.md`）的測試結果。逐項執行、逐項更新；未執行的項目標示「未測試」及原因，不視為通過。

## 測試環境

| 項目 | 內容 |
|---|---|
| App 版本 | 0.1.0（versionCode 1） |
| minSdk／targetSdk | 26／37 |
| 工具鏈 | AGP 9.5.3、Kotlin 2.4.21、Gradle 9.9.3 |
| 開發機 | Windows 10 Pro 19045 |
| 實機 | 2026-11-30 檢查過的實機：Xiaomi 14T Pro（2407FPN8EG，Android 16／API 36，HyperOS）；2026-12-01 沒有接上實機 |
| 模擬器 | 2026-12-01 安裝 Emulator 37.3.10 與 `system-images;android-36;google_apis;x86_64`，AVD `SonicLibre_Phone`（Pixel 7，1080×2400、420 dpi），WHPX 加速可開機；在這台筆電上開機約 6 分鐘。2026-12-02 完成 UI 檢查（第 4 節） |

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
- 授權記錄：Okio、listenablefuture 都是 Apache 2.0，階段 11 列入 NOTICE（已在 .ai/TASKS.md）。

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
| `ui/settings/PresetBackupViewModel` | 依賴 `android.net.Uri` 與 `PresetFiles`（ContentResolver）；JSON 解析與匯入規劃已由 `PresetJson`、`PresetImport` 測試 | 實機手動測試（.ai/TASKS.md「未測試」階段 7 B） |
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
| Minor | 匯出使用 `"wt"` 模式；少數 DocumentsProvider 不支援時會失敗 | 不會崩潰，會顯示「匯出失敗」。記錄到 .ai/TASKS.md，待實機用 Google Drive 等驗證 |
| Minor | Session 廣播 receiver 必須 exported，任何 App 都能送出假的 session 廣播，最多占用 8 個 session 並淘汰較早的 | Android 音效 session 協定本身的限制（其他 EQ App 也一樣）；只影響後備模式，不會崩潰。記錄為已知事項 |
| Minor（只有 debug） | 測試訊號 `AudioTrack.write` 失敗時寫入執行緒結束，但狀態仍是「播放中」，要先按停止才能重新播放 | Release 版不包含，不修正 |
| — | `DataStoreSettingsRepository` 在主執行緒用 `runBlocking` 讀第一筆設定 | 刻意的設計（避免第一個畫面閃出預設主題，檔案很小），維持現狀 |

## 4. UI（模擬器）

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

## 5. 各類別測試狀態總表

依 `.ai/prompts/09_TESTING_QA.md` 的分類。「✅ 實機」是 2026-11-29～30 在 Xiaomi 14T Pro 上確認過的；「⏳」是還沒測，原因寫在備註。

| 類別 | 項目 | 狀態 | 備註 |
|---|---|---|---|
| Build | 完整建置、Release（R8）、Lint、Kotlin 警告 | ✅ | 第 1 節 |
| Build | 權限、依賴、APK 大小 | ✅ | 第 1 節 |
| Unit Test | 純邏輯、Repository、ViewModel | ✅ | 第 2 節，182 項 |
| Instrumented Test | DataStore、Compose UI、AudioEffect 能力查詢 | ✅ 實機 | 2026-12-02 在 Xiaomi 14T Pro（Android 16）執行 11 項全過。AudioEffect 能力查詢 6 項（`AudioEffectCapabilitiesTest`）：queryEffects 列出 Equalizer／DynamicsProcessing／BassBoost／Virtualizer；Equalizer 5 段 60／230／910／3600／14000 Hz、−15～+15 dB，可建立、啟用、取得控制權；DynamicsProcessing 5 段與 10 段皆可建立並套用前級增益與限幅器；BassBoost、Virtualizer 皆 strengthSupported。發現：Equalizer 以 1 dB 為單位儲存增益（設 750 mB 讀回 800 mB）。其餘 5 項：DataStore 設定與自訂音效重開還原、毀損檔案回到內建、音效名稱對話框、About 授權對話框。第一次執行發現 `DataStoreRepositoriesTest.tearDown()` 回傳 `Unit?`（非 void）被 JUnit 拒絕，整個類別從未執行過，已修正 |
| Release 版 | R8 後 kotlinx.serialization 實際讀寫 | ⏳ | mapping 已確認保留 serializer；要裝 Release 版實際驗證 |
| AudioEffect | 初始化、釋放、頻段與增益範圍、啟用停用 | ✅ 實機 | audio_flinger 確認 ACTIVE 與釋放 |
| AudioEffect | DynamicsProcessing／Equalizer 切換、5／10 段、前級增益、限幅器 | 部分 ✅ 實機 | 切換與重建已確認；前級增益、限幅器的聆聽確認 ⏳ |
| AudioEffect | 全域優先（2026-11-30 改版後的程式） | ⏳ | 改版前的 session 0 實驗已聆聽確認；改版後的程式未實機測試 |
| AudioEffect | 聆聽測試、四種全域支援狀態的文字 | ⏳ | 只有 Unit Test |
| AudioEffect | 廣播後備（多個 App、切歌、暫停、關閉） | ✅ 實機（改版前） | Spotify＋測試訊號；改版後未重測 |
| AudioEffect | 控制權被搶與恢復、不支援裝置、DynamicsProcessing 失敗時退回 | ⏳ | 測試機無法自然觸發 |
| 背景服務 | 前景服務、通知按鈕、背景接收廣播 | ✅ 實機 | |
| 背景服務 | 鎖定螢幕／切換 App 30 分鐘、長時間 2 小時 | ⏳ | |
| 背景服務 | 被系統終止後重建；重建被拒絕時停止（2026-12-01 修正） | ⏳ | |
| 浮動面板 | 授權、拖曳、吸附、展開、進階頻段 | ✅ 實機 | |
| 浮動面板 | 拖曳到移除區關閉、旋轉後位置 | ⏳ | |
| 桌面小工具 | 放置、同步、服務停止時啟動、App 更新後狀態 | ✅ 實機 | HyperOS |
| 桌面小工具 | 重開機後、Android 11 以下、平板與車機桌面 | ⏳ | |
| 開機自動啟動、省電引導 | | ⏳ | |
| 多語言 | 九種語言主要頁面、語言切換、通知與小工具同步 | ✅ 實機 | 對話框、浮動面板逐語言截圖 ⏳；母語校對 ⏳ |
| UI | 橫式、平板、車機、分割畫面、字體縮放 | ✅ 模擬器 | 2026-12-02（第 4 節）；分割畫面以窄視窗模擬 |
| UI | TalkBack | ⏳ | 需要人工操作 |
| 資料 | 狀態還原、自訂預設、JSON 匯入匯出 | ⏳ | 只有 Unit Test（錯誤 JSON、越界值、超大檔、版本不相容都有 Unit Test） |
| 相容性 | Spotify、YouTube | ✅ 實機（改版前） | `docs/COMPATIBILITY.md` |
| 相容性 | YouTube Music、KKBOX、第三個串流 App | ⏳ | 09 要求至少三個 |

## 6. 裝置矩陣

| 裝置 | Android | EQ 引擎 | 頻段數 | BassBoost／Virtualizer | 全域音效支援 | 狀態 |
|---|---|---|---|---|---|---|
| Xiaomi 14T Pro（2407FPN8EG，HyperOS 3.0） | 16（API 36） | DynamicsProcessing（Equalizer 也可用） | DynamicsProcessing 5／10 段（App 定義）；Equalizer 的裝置頻段數未記錄 | 未記錄 | ✅ Supported（2026-11-29 實驗程式聆聽確認） | 已測（喇叭輸出；藍牙、有線耳機未測） |
| Pixel、Samsung 等其他廠牌 | — | — | — | — | — | **未測試**：沒有裝置 |
| 平板 | — | — | — | — | — | **未測試**：沒有裝置 |
| 一般 Android 車機 | — | — | — | — | — | **未測試**：沒有裝置 |
| API 26–27（沒有 DynamicsProcessing） | — | — | — | — | — | **未測試**：沒有裝置 |

下次接上 Xiaomi 14T Pro 時補上 Equalizer 引擎的裝置頻段數與 BassBoost／Virtualizer 支援情況（Settings → Developer tools 或 `dumpsys media.audio_flinger`）。

## 7. 未解決問題

| 嚴重度 | 問題 | 來源 |
|---|---|---|
| Major | 2026-11-30 改版後的主要流程（全域優先、聆聽測試、開機自動啟動、拖曳移除）還沒有任何實機測試 | .ai/TASKS.md「未測試」 |
| Minor | 車機矮螢幕（約 1280×480 dp）上 EQ 滑桿要捲動才看得到 | 2026-12-01 已改程式（600 dp 短視窗門檻、狀態移到右欄），畫面待驗證 |
| Minor | 浮動面板顯示「輕觸檢查」，但面板內沒有檢查按鈕 | .ai/TASKS.md「已知事項」，待使用者決定 |
| Minor | 德文 Navigation Rail「Einstellungen」貼齊左緣，可能被裁切 | .ai/TASKS.md「已知事項」，待母語校對 |
| Minor | 匯出用的 `"wt"` 模式在少數 DocumentsProvider 可能失敗（不會崩潰） | 第 3 節 |
| Minor | 假的 session 廣播可以占用 session（Android 協定限制） | 第 3 節 |

## 8. 正式發布前風險

1. **全域音效依裝置而異**：只在一台小米手機上確認過。其他廠牌可能完全無效或只部分生效；App 會偵測並請使用者聆聽確認，但不同裝置上的使用體驗還沒驗證過。
2. **背景存活**：各廠商的省電限制（小米、華為、OPPO、vivo、三星）可能讓服務被終止。省電引導頁面只寫好程式，還沒有在任何一個廠牌上驗證。
3. **Release 版**：R8 混淆後還沒有實際安裝執行，DataStore 讀寫與 Navigation 路由可能因混淆出錯（mapping 看起來正常）。
4. **翻譯**：九種語言都是 AI 初稿，沒有母語者校對。
5. **Virtualizer 已 deprecated（API 35+）**：保留與否還沒決定；未來 Android 版本可能移除。
6. **商店政策**：`SYSTEM_ALERT_WINDOW` 與 `FOREGROUND_SERVICE_SPECIAL_USE` 上架時都需要說明用途。
7. **沒有儀器測試**：DataStore、Compose UI 只能靠手動測試，日後修改容易造成回歸。
