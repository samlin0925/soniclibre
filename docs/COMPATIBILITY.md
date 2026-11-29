# SonicLibre — App 相容性表

SonicLibre 以兩種方式對其他 App 的音訊套用 EQ：

- **廣播模式**：播放器在開始／停止播放時送出 `ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION`／`ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION`，SonicLibre 對該 session 掛上效果。
- **相容模式**：對全域輸出（session 0）套用效果，用於不送廣播的 App（尚未實作）。

驗證方式：實際播放並以 `adb shell dumpsys media.audio_flinger` 確認效果掛在該 App 的 session 上且為 ACTIVE；聆聽確認另列。只改變 UI 數值不算生效。

| App | 版本 | 裝置／Android | 送出廣播 | 廣播模式 | 相容模式 | 備註 |
|---|---|---|---|---|---|---|
| Spotify | 9.2.2.2593 | Xiaomi 14T Pro／16 | ✅ | ✅（DynamicsProcessing ACTIVE） | 未測（未實作） | 播放時 OPEN、暫停時 CLOSE；恢復播放沿用同一 session ID。聆聽未確認。2026-11-29 |
| YouTube Music | — | — | 未測 | 未測 | 未測 | |
| KKBOX | — | — | 未測 | 未測 | 未測 | 測試機未安裝 |

## 已知限制
- 系統只接受已分配的 session ID；以 `adb shell am broadcast` 送出任意 ID 會建立失敗（`Error: -3`）。測試請使用實際播放器。
- 目前只有 Debug 版在 App 程序存活時接收廣播；正式版由前景服務接收（階段 5）。
