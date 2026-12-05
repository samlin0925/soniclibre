# 翻譯校對清單

所有非英文字串都由 **AI 翻譯**，未經母語者校對。因預算考量不安排付費校對（2026-12-05 決定），直接以 AI 翻譯發布；歡迎母語者提供修正。每個 `values-*/strings.xml` 開頭都有相同標示；某語言經母語者校對後請移除該標示，並在下表記錄。

用詞依 [GLOSSARY.md](GLOSSARY.md)。英文原文在 `app/src/main/res/values/strings.xml`。

## 狀態

| 語言 | 檔案 | 狀態 | 校對者 | 日期 |
|---|---|---|---|---|
| 繁體中文 | `values-zh-rTW` | AI 翻譯，未校對 | | |
| 简体中文 | `values-zh-rCN` | AI 翻譯，未校對 | | |
| 日本語 | `values-ja` | AI 翻譯，未校對 | | |
| 한국어 | `values-ko` | AI 翻譯，未校對 | | |
| Español | `values-es` | AI 翻譯，未校對 | | |
| Français | `values-fr` | AI 翻譯，未校對 | | |
| Deutsch | `values-de` | AI 翻譯，未校對 | | |
| Português (BR) | `values-pt-rBR` | AI 翻譯，未校對 | | |

## F-Droid 商店文字

`fastlane/metadata/android/<語系>/` 的標題、簡短說明（上限 80 字元）、完整說明（上限 4000 字元）、`changelogs/<versionCode>.txt`。英文為原文。這些檔案會原樣顯示在商店，不能加註解，所以校對狀態記錄在這裡。

| 語系 | 狀態 | 校對者 | 日期 |
|---|---|---|---|
| `zh-TW` | AI 初稿（2026-12-01），未校對 | | |
| `zh-CN` | AI 初稿（2026-12-03），未校對 | | |
| `ja-JP` | AI 初稿（2026-12-03），未校對 | | |
| `ko-KR` | AI 初稿（2026-12-03），未校對 | | |
| `es-ES` | AI 初稿（2026-12-03），未校對 | | |
| `fr-FR` | AI 初稿（2026-12-03），未校對 | | |
| `de-DE` | AI 初稿（2026-12-03），未校對 | | |
| `pt-BR` | AI 初稿（2026-12-03），未校對 | | |

用詞同樣依 [GLOSSARY.md](GLOSSARY.md)；修改 App 功能說明時，九種語言要一起更新。

## 母語者校對時請特別確認

1. **核心用語**：Equalizer、Preset、Preamp、Virtualizer 的譯法是否為當地 Android 使用者熟悉的說法（見 GLOSSARY.md）。
2. **「All audio」／「Apps that connect」兩種模式名稱**：要短、能一眼分辨，且出現在說明文字中時也自然。
3. **不可誇大生效狀態**：「未確認」、「Not confirmed」等字樣必須保留，不能譯成「已生效」之類的意思。
4. **長度**（版面空間有限，未實機截圖）：
   - 通知按鈕（最多 3 個並排）：`notification_action_*`。德文「Bedienfeld ausblenden」、法文「Masquer le panneau」可能被截斷。
   - 桌面小工具名稱與說明：`widget_*_label`、`widget_*_description`（小工具清單）。
   - 浮動面板：`overlay_advanced`、`overlay_less`、`overlay_hide`（窄寬度面板）。
   - 底部導覽：`nav_*`（法文「Préréglages」、葡文「Predefinições」較長）。
   - 設定項目標題：`settings_floating_panel`（德文「Schwebendes Bedienfeld」）、`settings_start_on_boot`。
5. **複數**：西文、法文、葡文的 `many` 目前與 `other` 相同；日、韓、中文只有 `other`，句子在數量為 1 時是否仍自然（例如 `backup_export_summary`）。
6. **術語說明文字**：`connection_info_how_body`、`connection_info_fallback_body`、`connection_info_limits_body` 篇幅長，請確認語意正確且易懂。
7. **系統設定名稱**：`guide_*` 中引用的系統畫面名稱（「不要最佳化」、「Don't optimize」等）應與該語言 Android 系統的實際用語一致；各廠商可能不同。

## 不需翻譯

- `app_name`、`language_name_*`（各語言以自己的語言顯示）、`dev_*`（只在 Debug 版顯示的開發者工具）皆標示 `translatable="false"`。
