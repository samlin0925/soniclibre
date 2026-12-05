# SonicLibre

免費、開放原始碼的 Android 系統等化器，適用於手機、平板及 Android 車機。

[English](README.md)

**第一次使用？**請看[使用說明](docs/user-guide/zh-TW.md)。

SonicLibre 在背景運作，調整你正在聽的聲音。不需要先選擇播放器：打開 App 就能調整 EQ。沒有廣告、沒有內購、不需要帳號、沒有網路權限，也不收集任何資料。

> **狀態：**早期版本，目前只在一台裝置上測試過（Xiaomi 14T Pro，Android 16）。可以[下載 APK](#下載與驗證)或[從原始碼建置](#從原始碼建置)。尚未上架 F-Droid 或 Google Play。

## 功能

- **優先套用到所有音訊。**裝置支援時，SonicLibre 把等化器套用到系統的全域輸出；不支援時，改為套用到會通知音訊 session 的 App，並且一律清楚顯示 EQ 實際套用到哪裡。
- **等化器：**5 或 10 段（Android 9 以上使用 DynamicsProcessing，Android 8 使用裝置的 Equalizer）、前級增益、限幅器，以及裝置支援時的 Bass Boost 與 Virtualizer。
- **音效：**內建曲線、自訂音效，以及 JSON 匯入匯出。
- **耳機校正：**匯入 [AutoEq](https://autoeq.app) 為你的耳機提供的檔案，在你的 EQ 之後套用，切換音效時會保留。
- **依輸出裝置記住 EQ**（選用）：藍牙耳機、有線耳機、USB 音訊與喇叭各自保留 EQ，SonicLibre 會自動切換。
- **快速控制：**通知、快速設定開關、顯示在其他 App 上層的浮動面板，以及兩種桌面小工具。
- **開機時自動啟動**（選用），適合隨車子發動而開機的車機。
- **自適應版面**：手機、平板，以及又寬又矮的車機螢幕。
- **九種語言：**English、繁體中文、简体中文、日本語、한국어、Español、Français、Deutsch、Português (Brasil)。

## 需求與限制

- Android 8.0（API 26）以上，不需要 Google Play 服務。
- **「所有音訊」能否生效取決於裝置。**Android 允許 App 提出要求，但部分廠商會忽略或限制。SonicLibre 會盡可能檢查，並請你親自聆聽確認一次；不會為了檢查而錄音。
- 後備模式只涵蓋會通知音訊 session 的播放器（Spotify 會，YouTube 不會）。請先啟動 SonicLibre 再播放，或暫停後重新播放。
- 不支援 Android Auto 與 Android Automotive OS；可在執行一般 Android 的車機上使用。
- 部分廠商的省電功能會關閉背景 App，App 內提供相關設定的捷徑。

權限與資料處理請見 [PRIVACY.md](PRIVACY.md)。

## 下載與驗證

已簽章的 APK 放在 [GitHub Releases](https://github.com/samlin0925/soniclibre/releases)，每個 APK 附有 `.sha256` 校驗檔。自行建置的 Debug 版與正式版簽章不同，彼此切換時需要先解除安裝。

驗證下載的檔案：

```sh
sha256sum -c SonicLibre-vX.Y.Z.apk.sha256          # Windows：Get-FileHash SonicLibre-vX.Y.Z.apk -Algorithm SHA256
apksigner verify --print-certs SonicLibre-vX.Y.Z.apk  # apksigner 在 Android SDK 的 build-tools 內
```

`Signer #1 certificate SHA-256 digest` 必須是：

```
b1e37d4be95a371ce26e6443eacc552823ee750cf1dee5b4f82fe518aeeab54e
```

## 從原始碼建置

需要 JDK 17 以上（專案使用 Temurin 21），以及含 platform 37 的 Android SDK。

```sh
git clone <儲存庫網址>
cd soniclibre
./gradlew assembleDebug        # Windows：.\gradlew.bat assembleDebug
```

APK 會產生在 `app/build/outputs/apk/debug/app-debug.apk`。其他常用工作：

| 工作 | 說明 |
|---|---|
| `./gradlew test` | Unit Test |
| `./gradlew lint` | Android Lint（缺少翻譯視為錯誤） |
| `./gradlew connectedDebugAndroidTest` | 在已連接的裝置或模擬器上執行儀器測試 |
| `./gradlew assembleRelease` | Release 版（未設定簽章金鑰時為未簽署，見 [docs/release/RELEASE.md](docs/release/RELEASE.md)） |

## 安裝到 Android 車機（側載）

多數車機沒有 Google Play，需要直接安裝 APK：

1. 把 APK 複製到 USB 隨身碟或車機的儲存空間。
2. 用車機的檔案管理器開啟，系統詢問時允許該 App 安裝（「安裝不明應用程式」）。
   沒有檔案管理器時，開啟 USB 偵錯（或無線偵錯），從電腦執行 `adb install app-debug.apk`。
3. 打開 SonicLibre 一次。Android 只會把「開機完成」通知送給至少開啟過一次的 App。
4. 在 SonicLibre 的**設定**中，若要每次發動車子都自動執行，開啟**開機時自動啟動**，並依照**讓 SonicLibre 持續執行**關閉它的電池最佳化。

## 參與貢獻

歡迎回報問題、提供裝置測試結果與修正翻譯。請見 [CONTRIBUTING.md](CONTRIBUTING.md)（英文）、[開發藍圖](ROADMAP.md)與[行為準則](CODE_OF_CONDUCT.md)。安全性問題請依 [SECURITY.md](SECURITY.md) 私下回報。版本變更記錄在 [CHANGELOG.md](CHANGELOG.md)。

## 授權

Copyright (C) 2026 Sam Lin

SonicLibre 是自由軟體，採用 [GNU General Public License v3.0 or later](LICENSE)（`GPL-3.0-or-later`）。你可以使用、研究、分享及修改。散布修改版時，必須以相同授權公開原始碼。

[NOTICE](NOTICE) 依 GPL 第 7 條附加以下條款：

- 複製品與修改版都必須在 App 的「關於」頁面與 NOTICE 檔中保留「Original author: Sam Lin」作者標示及版權聲明。
- 修改版必須標明已修改，不得冒充原版 SonicLibre，也不得以作者名義宣傳。

第三方元件（AndroidX、Kotlin、kotlinx、Okio、Material Icons 等採 Apache 2.0；Protocol Buffers 採 BSD 3-Clause）列於 [NOTICE](NOTICE)。所有原始檔都有 SPDX 標頭，儲存庫符合 [REUSE](https://reuse.software) 規範。

## 聯絡

意見回饋：請使用 App 內的**設定 > 關於 SonicLibre > 聯絡與意見回饋**。問題回報與功能建議：[GitHub Issues](https://github.com/samlin0925/soniclibre/issues)。使用上的疑問：[GitHub Discussions](https://github.com/samlin0925/soniclibre/discussions/categories/q-a)。

（英文版 [README.md](README.md) 為主要版本；兩者內容不一致時以英文版為準。）
