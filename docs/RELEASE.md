# 發布流程

維護者發布 SonicLibre 的步驟：簽章金鑰、GitHub 設定、發布一個版本、驗證，以及 Debug 與 Release 的差異。

## 自動化流程一覽

| Workflow | 觸發 | 內容 |
|---|---|---|
| `.github/workflows/ci.yml` | push 到 `main`、Pull Request、手動 | Gradle Wrapper 驗證 → `assembleDebug assembleRelease test lint` → 依賴授權檢查（`checkLicense`）→ `reuse lint`；失敗時上傳報告 |
| `.github/workflows/release.yml` | push `v*` tag | 檢查 tag 與 `versionName` 一致 → 從 CHANGELOG 取出版本說明 → test、lint、授權檢查 → 還原 keystore、建置簽章 APK、刪除 keystore → `apksigner verify` → SHA-256 → 建立 **草稿** GitHub Release（附 APK 與 `.sha256`） |
| `.github/dependabot.yml` | 每週 | Gradle 依賴與 GitHub Actions 的更新 PR |

- 所有 Actions 都 pin 在 commit SHA（後面註解版本號），Dependabot 會一起更新。
- 預設權限 `contents: read`；只有 Release job 有 `contents: write`（建立 Release）。
- Release 一律先建立為草稿，確認內容後再手動按 **Publish**。tag 含 `-`（例如 `v0.1.0-rc.1`）時標為 pre-release。

## 一次性設定

### 1. 建立簽章金鑰

金鑰只建立一次，之後每個版本都用同一把。**遺失金鑰或密碼，已安裝的使用者就無法更新**，只能解除安裝後重裝新簽章的 App（設定與自訂預設會遺失）。

```powershell
keytool -genkeypair -v -keystore soniclibre-release.jks -alias soniclibre `
  -keyalg RSA -keysize 4096 -validity 10000 `
  -dname "CN=Sam Lin, O=SonicLibre"
```

- `keytool` 在 JDK 的 `bin` 內。
- 會詢問 keystore 密碼；PKCS12 格式的 key 密碼與 keystore 密碼相同。
- 檔案放在 repository **外面**（例如密碼管理器的附件或加密磁碟）。`.gitignore` 已排除 `*.jks`、`*.keystore`、`keystore.properties`，但仍不要放進專案資料夾。

### 2. 備份

至少兩份、放在不同地方，例如：

- 密碼管理器（keystore 檔案作為附件，密碼與 alias 記在同一筆）；
- 加密的 USB 隨身碟或離線備份。

每年確認一次備份能打開（`keytool -list -v -keystore <檔案>`）。

### 3. 記下憑證指紋

```powershell
keytool -list -v -keystore soniclibre-release.jks -alias soniclibre
```

把 `SHA256:` 那一行加到 README 的「Verify the download」章節（英文與繁中兩份）。指紋是公開資訊，用來讓使用者確認 APK 來自本專案；它不會變，除非換金鑰。

### 4. GitHub 設定（推上 GitHub 後）

**Settings → Secrets and variables → Actions → New repository secret**：

| Secret | 內容 |
|---|---|
| `SONICLIBRE_KEYSTORE_BASE64` | keystore 檔案的 Base64（見下方命令） |
| `SONICLIBRE_KEYSTORE_PASSWORD` | keystore 密碼 |
| `SONICLIBRE_KEY_ALIAS` | `soniclibre` |
| `SONICLIBRE_KEY_PASSWORD` | key 密碼（PKCS12 與 keystore 密碼相同） |

產生 Base64（PowerShell）：

```powershell
[Convert]::ToBase64String([IO.File]::ReadAllBytes("D:\path\soniclibre-release.jks")) | Set-Clipboard
```

其他設定：

- **Settings → Code security**：開啟 **Private vulnerability reporting**（SECURITY.md 使用）、**Dependabot alerts**、**Secret scanning** 與 **Push protection**。
- **Settings → Actions → General → Workflow permissions**：選 **Read repository contents and packages permissions**（workflow 內已個別宣告需要的權限）。
- 建議為 `main` 設定 branch protection，要求 CI 通過。
- 把文件中的 `OWNER/soniclibre` 換成實際的儲存庫路徑（`grep -rn "OWNER/" .`）。

### 5. 本機簽章（選用）

本機要建置簽章版時，在專案根目錄建立 `keystore.properties`（不會被提交）：

```properties
storeFile=D:/path/soniclibre-release.jks
storePassword=...
keyAlias=soniclibre
keyPassword=...
```

或設定環境變數 `SONICLIBRE_KEYSTORE_FILE`、`SONICLIBRE_KEYSTORE_PASSWORD`、`SONICLIBRE_KEY_ALIAS`、`SONICLIBRE_KEY_PASSWORD`（CI 使用這種方式，優先於檔案）。兩者都沒有時 `assembleRelease` 產生未簽章的 APK。

## 發布一個版本

1. 確認 `main` 的 CI 通過，手動測試清單（`docs/MANUAL_TEST_CHECKLIST.md`）中與本版相關的項目已在實機確認。
2. 在 `app/build.gradle.kts`：
   - `versionName` 改成新版本（例如 `0.1.0`）；
   - `versionCode` 加 1（每個發布的 APK 都加 1，含 pre-release；見 CONTRIBUTING.md）。
3. 在 `CHANGELOG.md` 把 `## [Unreleased]` 的內容移到 `## [0.1.0] - YYYY-MM-DD`，並留下空的 `## [Unreleased]`。
4. 提交並推送：`git commit -m "chore(release): 0.1.0"`。
5. 建立並推送 tag：

   ```sh
   git tag -a v0.1.0 -m "SonicLibre 0.1.0"
   git push origin v0.1.0
   ```

6. 等 Release workflow 完成，打開 **Releases** 裡的草稿，確認：
   - 附件有 `SonicLibre-v0.1.0.apk` 與 `SonicLibre-v0.1.0.apk.sha256`；
   - 說明內容來自 CHANGELOG，SHA-256 與憑證指紋正確（指紋與 README 一致）；
   - 下載 APK 後自行驗證一次（見下方）並安裝到實機。
7. 按 **Publish release**。

workflow 失敗時：修正後刪除 tag 再重推（`git tag -d v0.1.0; git push origin :refs/tags/v0.1.0`）。已發布（非草稿）的版本不要重用版本號，改發下一個 PATCH。

## 第一次：以測試 tag 驗證 workflow

正式發布前先跑一次，確認 APK、SHA-256 與說明正確產生。可以在 fork 或正式儲存庫進行（草稿 Release 只有有寫入權限的人看得到）：

1. 暫時把 `versionName` 改成 `0.1.0-rc.1`（不必提交到 `main`，可在測試分支）。
2. 推送 tag `v0.1.0-rc.1`。CHANGELOG 沒有這個版本的章節時，pre-release 會使用 `[0.1.0]`，再沒有就使用 `[Unreleased]`。
3. 檢查草稿 Release 與附件，驗證 APK 簽章與 SHA-256。
4. 刪除草稿 Release 與測試 tag。

## 驗證 APK

```sh
# SHA-256（Windows：Get-FileHash SonicLibre-v0.1.0.apk -Algorithm SHA256）
sha256sum -c SonicLibre-v0.1.0.apk.sha256

# 簽章憑證（apksigner 在 Android SDK 的 build-tools 內）
apksigner verify --print-certs SonicLibre-v0.1.0.apk
```

`Signer #1 certificate SHA-256 digest` 必須與 README 公布的指紋相同。

## Debug 與 Release 的差異

| | Debug | Release |
|---|---|---|
| `applicationId` | `com.soniclibre.app.debug`（可與 Release 同時安裝） | `com.soniclibre.app` |
| `versionName` | 加上 `-debug` | 與 tag 相同 |
| 簽章 | Android SDK 的 debug 金鑰（每台電腦不同） | 專案的 release 金鑰 |
| R8 縮減與資源壓縮 | 關閉 | 開啟 |
| 開發者工具（測試訊號、模擬不支援全域音效、強制 EQ 引擎） | 有（Settings → Developer tools） | 無（程式碼不在 APK 內） |
| Log | 含 debug 等級 | 不輸出 debug log；warning 不含其他 App 的套件名稱 |
| Unit Test 覆蓋率 instrumentation | 開啟 | 關閉 |

不同簽章的 APK 不能互相覆蓋安裝；從自行建置的版本改用正式版，需要先解除安裝。

## 發布前的安全檢查

第一次公開儲存庫前，以及之後每次發布前：

- 掃描 Git 歷史是否誤提交敏感資料（例如用 [gitleaks](https://github.com/gitleaks/gitleaks)：`gitleaks git .`，或至少 `git log --all -p | grep -iE "password|secret|token|BEGIN .*PRIVATE KEY"`）。
- 確認沒有 `*.jks`、`*.keystore`、`keystore.properties`、`local.properties` 被追蹤：`git ls-files | grep -iE "jks|keystore|local.properties"`。
- 確認 Release 說明列出支援範圍、已知限制（全域音效依裝置而異、後備模式只涵蓋送出 session 廣播的播放器、不支援 Android Auto／AAOS）與 `docs/COMPATIBILITY.md` 連結。這些內容來自 CHANGELOG 的版本章節，寫 CHANGELOG 時就要包含。

## 尚未處理

- F-Droid：`fastlane/metadata/android/<locale>/` 與 Reproducible Build 評估（見 ROADMAP.md）。
- Google Play：第一版不處理。
