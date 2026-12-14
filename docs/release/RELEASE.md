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

以下步驟由維護者在自己的終端機執行。密碼只在本機輸入，不要貼到聊天、Issue 或指令參數裡。

### 1. 準備密碼

金鑰只建立一次，之後每個版本都用同一把。**遺失金鑰或密碼，已安裝的使用者就無法更新**，只能解除安裝後重裝新簽章的 App（設定與自訂預設會遺失）。

- 先在密碼管理器建立一筆「SonicLibre 簽章金鑰」，產生一組長密碼（24 字元以上；只用英數字可避免 PowerShell 特殊字元問題）。
- **先存好密碼，再建立金鑰。**

### 2. 建立簽章金鑰

金鑰放在 repository **外面**。`.gitignore` 已排除 `*.jks`、`*.keystore`、`keystore.properties`，但仍不要放進專案資料夾。

```powershell
New-Item -ItemType Directory -Force "$env:USERPROFILE\Documents\soniclibre-signing"
cd "$env:USERPROFILE\Documents\soniclibre-signing"
keytool -genkeypair -v -keystore soniclibre-release.jks -alias soniclibre `
  -keyalg RSA -keysize 4096 -validity 10000 `
  -dname "CN=Sam Lin, O=SonicLibre"
```

- `keytool` 在 JDK 的 `bin` 內（Temurin 21 安裝後已在 PATH）。
- 會詢問兩次 keystore 密碼，輸入時不顯示；貼上第 1 步的密碼。PKCS12 格式的 key 密碼與 keystore 密碼相同。
- `CN=Sam Lin` 會寫進憑證，任何人都看得到，與 About 頁的作者標示一致。

### 3. 備份

至少兩份、放在不同地方，例如：

- 密碼管理器（keystore 檔案作為第 1 步那一筆的附件，密碼與 alias 記在同一筆）；
- 加密的 USB 隨身碟、雲端加密資料夾或離線備份。

每年確認一次備份能打開（`keytool -list -v -keystore <檔案>`）。

### 4. 設定 GitHub Secrets

在金鑰所在資料夾執行（需先 `gh auth login`）。密碼由 `gh` 提示「Paste your secret」時貼上，不會留在指令紀錄裡：

```powershell
gh secret set SONICLIBRE_KEYSTORE_BASE64 --repo samlin0925/soniclibre --body ([Convert]::ToBase64String([IO.File]::ReadAllBytes("$PWD\soniclibre-release.jks")))
gh secret set SONICLIBRE_KEY_ALIAS --repo samlin0925/soniclibre --body soniclibre
gh secret set SONICLIBRE_KEYSTORE_PASSWORD --repo samlin0925/soniclibre
gh secret set SONICLIBRE_KEY_PASSWORD --repo samlin0925/soniclibre
```

keystore 的 Base64 用 `--body` 傳入，不要用管線（`|`）：Windows PowerShell 5.1 經管線傳給外部程式時會在結尾加上 CRLF。

| Secret | 內容 |
|---|---|
| `SONICLIBRE_KEYSTORE_BASE64` | keystore 檔案的 Base64 |
| `SONICLIBRE_KEYSTORE_PASSWORD` | keystore 密碼 |
| `SONICLIBRE_KEY_ALIAS` | `soniclibre` |
| `SONICLIBRE_KEY_PASSWORD` | key 密碼（與 keystore 密碼相同） |

確認（只列名稱，看不到內容）：`gh secret list --repo samlin0925/soniclibre`。未設定時 Release workflow 會在簽章前停止並顯示「Secret SONICLIBRE_KEYSTORE_BASE64 is not set」，不會產生未簽章的 APK。

### 5. 記下憑證指紋

```powershell
keytool -list -v -keystore soniclibre-release.jks -alias soniclibre
```

把 `SHA256:` 那一行加到 README 的「Verify the download」章節（英文與繁中兩份）。指紋是公開資訊，用來讓使用者確認 APK 來自本專案；它不會變，除非換金鑰。

### 6. GitHub 其他設定

- **Settings → Code security**（儲存庫改為公開後）：開啟 **Private vulnerability reporting**（SECURITY.md 使用）、**Dependabot alerts**、**Secret scanning** 與 **Push protection**。
- **Settings → Actions → General → Workflow permissions**：選 **Read repository contents and packages permissions**（workflow 內已個別宣告需要的權限）。2026-12-02 已設定。
- 為 `main` 設定 branch protection，要求 CI 通過（私有儲存庫需付費方案，改為公開後再設）。

### 7. 本機簽章（選用）

本機要建置簽章版時，在專案根目錄建立 `keystore.properties`（不會被提交）：

```properties
storeFile=D:/path/soniclibre-release.jks
storePassword=...
keyAlias=soniclibre
keyPassword=...
```

或設定環境變數 `SONICLIBRE_KEYSTORE_FILE`、`SONICLIBRE_KEYSTORE_PASSWORD`、`SONICLIBRE_KEY_ALIAS`、`SONICLIBRE_KEY_PASSWORD`（CI 使用這種方式，優先於檔案）。兩者都沒有時 `assembleRelease` 產生未簽章的 APK。

## 發布一個版本

1. 確認 `main` 的 CI 通過，手動測試清單（`docs/testing/MANUAL_TEST_CHECKLIST.md`）中與本版相關的項目已在實機確認。
2. 在 `app/build.gradle.kts`：
   - `versionName` 改成新版本（例如 `0.1.0`）；
   - `versionCode` 加 1（每個發布的 APK 都加 1，含 pre-release；見 CONTRIBUTING.md）。
3. 在 `CHANGELOG.md` 把 `## [Unreleased]` 的內容移到 `## [0.1.0] - YYYY-MM-DD`，並留下空的 `## [Unreleased]`。
   同時為 F-Droid 新增 `fastlane/metadata/android/<語言>/changelogs/<versionCode>.txt`（每種語言一份，500 字元以內）。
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
- 確認 Release 說明列出支援範圍、已知限制（全域音效依裝置而異、後備模式只涵蓋送出 session 廣播的播放器、不支援 Android Auto／AAOS）與 `docs/testing/COMPATIBILITY.md` 連結。這些內容來自 CHANGELOG 的版本章節，寫 CHANGELOG 時就要包含。

## F-Droid

### Metadata（在本 repository）

`fastlane/metadata/android/<語言>/`，F-Droid 建置時直接讀取：

| 檔案 | 限制 |
|---|---|
| `title.txt` | 50 字元 |
| `short_description.txt` | 80 字元 |
| `full_description.txt` | 4000 字元，可用簡單 HTML（`<b>`、`<i>`、`<ul><li>`） |
| `changelogs/<versionCode>.txt` | 500 字元，每個版本一份 |
| `images/icon.png` | 512×512；沒有時使用 APK 內的圖示 |
| `images/phoneScreenshots/1.png`… | 手機截圖；另有 `sevenInchScreenshots`、`tenInchScreenshots`（平板）、`featureGraphic.png`（1024×500） |

目前有九種語言：`en-US`（沒有對應語言時的預設）、`zh-TW`、`zh-CN`、`ja-JP`、`ko-KR`、`es-ES`、`fr-FR`、`de-DE`、`pt-BR`。英文以外為 AI 翻譯。內容與 README 的功能、限制一致，修改時兩邊一起改。

**尚缺**：截圖（待模擬器 UI 檢查或實機）與正式圖示。

### Reproducible Build 評估（2026-12-01）

目標是讓 F-Droid 自行建置後與 GitHub Release 的 APK 比對，一致時直接發布**我們簽章**的 APK。好處是使用者可在 GitHub 版與 F-Droid 版之間直接更新（簽章相同），F-Droid 也不需要另外保管金鑰。

已處理或確認：

- `dependenciesInfo { includeInApk = false }`：AGP 預設把以 Google 金鑰加密的依賴清單放進簽章區塊，F-Droid 不接受（2026-12-01 已關閉）。
- `.gitattributes` 統一 LF，Windows 與 Linux 取出的原始碼相同。
- APK 內檔案時間固定為 1981-01-01；`META-INF/version-control-info.textproto` 只含 commit hash，同一個 tag 結果相同。
- 同一台電腦（Windows、Temurin 21）`clean` 後建置兩次，未簽章 Release APK 的 SHA-256 完全相同。
- 不使用 NDK（沒有原生程式碼）、沒有專有依賴、沒有追蹤或網路功能，不會被標 Anti-Features。

跨環境比對（2026-12-14）：

- GitHub Release 的 `SonicLibre-v0.3.0.apk`（GitHub Actions，Ubuntu 24.04、Temurin 21）去掉 APK Signing Block 並修正 central directory 位移後，與本機（Windows 10、Temurin 21）`git clone --branch v0.3.0` 建置的 `app-release-unsigned.apk` **逐位元組相同**（2,246,745 位元組，133 個項目，含 `baseline.prof`）。這正是 F-Droid 驗證的方式（把上游簽章複製到自己的建置結果）。
- 必須從完整的 git clone 建置：用 `git worktree` 取出時，AGP 找不到 `.git` 目錄，`META-INF/version-control-info.textproto` 會變成 `NO_VALID_GIT_FOUND`，結果就不同。F-Droid 以 clone 取得原始碼，不受影響。
- 簽章：只有 v2（minSdk 26，無 v1）；憑證 SHA-256 `b1e37d4be95a371ce26e6443eacc552823ee750cf1dee5b4f82fe518aeeab54e`。

尚未確認（**未測試**）：

- F-Droid 建置伺服器（Debian trixie）本身的輸出：要等實際建置，或以 fdroidserver 的 Docker 映像在本機試建。
- **`platforms;android-37.2` 是風險**（2026-12-14 查證）：fdroidserver master 的 buildserver 映像預設只裝到 `platforms;android-33`，但 `platforms/` 目錄可寫入，意在讓 Gradle 自行下載。社群回報（2026-11）compileSdk 37 在 F-Droid 上出現 `Failed to find target with hash string 'android-37'`，可行的做法是改為 `minorApiLevel = 0`（android-37.0）；沒有找到任何 37.1／37.2 在 F-Droid 建置成功的例子。SonicLibre 不能退回 37.0（Compose 1.13 要求 ≥ 37.1），而且改寫 compileSdk 可能讓結果與 GitHub 版不同。對策依序：先用 fdroidserver Docker 試建；失敗時在 recipe 的 `prebuild` 以 `sdkmanager 'platforms;android-37.2'` 安裝（未驗證 F-Droid 是否允許）；再不行就在 Merge Request 詢問維護者。來源：fdroidserver `buildserver/provision-android-sdk`、Heliopsy/tix-mobile PR #144、Suzora/Karasu PR #129。
- JDK：映像安裝 Debian trixie 的 `default-jdk-headless`（版本未從原始碼確認）。

### 提交到 fdroiddata（第一次發布後）

F-Droid 的 build recipe 放在 [fdroiddata](https://gitlab.com/fdroid/fdroiddata) 的 `metadata/com.soniclibre.app.yml`，以 Merge Request 提交。草稿：

```yaml
Categories:
  - Multimedia
  - Volume  # fdroiddata config/categories.yml 沒有音訊／等化器分類；Volume 是「Manage volume setting」，最接近
License: GPL-3.0-or-later
AuthorName: Sam Lin
SourceCode: https://github.com/samlin0925/soniclibre
IssueTracker: https://github.com/samlin0925/soniclibre/issues
Changelog: https://github.com/samlin0925/soniclibre/blob/main/CHANGELOG.md

AutoName: SonicLibre

RepoType: git
Repo: https://github.com/samlin0925/soniclibre.git
Binaries: https://github.com/samlin0925/soniclibre/releases/download/v%v/SonicLibre-v%v.apk

Builds:
  - versionName: 0.3.0
    versionCode: 3
    commit: bde6f48b66bc0517fcb5095001d66c788ee6f8f1  # 文件要求完整 commit hash，不用 tag 名稱
    subdir: app
    gradle:
      - yes

AllowedAPKSigningKeys: b1e37d4be95a371ce26e6443eacc552823ee750cf1dee5b4f82fe518aeeab54e

AutoUpdateMode: Version
UpdateCheckMode: Tags
CurrentVersion: 0.3.0
CurrentVersionCode: 3
```

- 提交前用 `fdroid lint` 與 `fdroid build -v -l com.soniclibre.app`（[fdroidserver](https://gitlab.com/fdroid/fdroidserver)）在本機或 Docker 試建。
- `Binaries` 讓 F-Droid 比對建置結果，一致時發布上游簽章的 APK，不一致就不發布該版本；`AllowedAPKSigningKeys` 是 `fdroid update` 檢查簽章憑證用，非必要但建議保留。
- `AutoUpdateMode: Version` 搭配 `UpdateCheckMode: Tags` 時不需要 pattern，直接使用找到的 tag（`v0.3.0` 這種名稱可以）。
- `UpdateCheckMode: Tags` 讓 F-Droid 在新 tag 出現時自動加入新版本。

## Google Play

第一版不處理（見 ROADMAP.md）。
