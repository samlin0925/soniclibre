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
