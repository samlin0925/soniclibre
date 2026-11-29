# SonicLibre — App 相容性表

SonicLibre 以兩種方式對其他 App 的音訊套用 EQ：

- **廣播模式**：播放器在開始／停止播放時送出 `ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION`／`ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION`，SonicLibre 對該 session 掛上效果。
- **相容模式**：使用者在設定中開啟後，改為只對全域輸出（session 0）套用效果，涵蓋不送廣播的 App；此時不再對個別 App 的 session 掛效果，避免同一音訊被處理兩次。

驗證方式：實際播放並以 `adb shell dumpsys media.audio_flinger` 確認效果掛在該 App 的 session 上且為 ACTIVE；聆聽確認另列。只改變 UI 數值不算生效。

| App | 版本 | 裝置／Android | 送出廣播 | 廣播模式 | 相容模式 | 備註 |
|---|---|---|---|---|---|---|
| Spotify | 9.2.2.2593 | Xiaomi 14T Pro／16 | ✅ | ✅（DynamicsProcessing ACTIVE） | ✅（聆聽確認） | 播放時 OPEN、暫停時 CLOSE；恢復播放沿用同一 session ID。相容模式下 Spotify session 不掛效果，由 session 0 處理。2026-11-29 |
| YouTube | 21.47.483 | Xiaomi 14T Pro／16 | ❌ | — | ✅（實驗） | 不送廣播（播放 session 2633 未收到 OPEN）。session 0 實驗：Equalizer 與 DynamicsProcessing 皆建立成功並 ACTIVE，聆聽確認明顯生效。2026-11-29 |
| YouTube Music | — | — | 未測 | 未測 | 未測 | 測試時無可續播內容，改測 YouTube |
| KKBOX | — | — | 未測 | 未測 | 未測 | 測試機未安裝 |

## 裝置層級：全域輸出（session 0）實驗
| 裝置／Android | Equalizer on session 0 | DynamicsProcessing on session 0 | 同一 chain 的廠商效果 | 備註 |
|---|---|---|---|---|
| Xiaomi 14T Pro／16（HyperOS 3.0） | ✅ ACTIVE，聆聽確認生效 | ✅ ACTIVE，聆聽確認生效 | DAP（Dolby）開啟、MiSound 關閉；與 SonicLibre 效果並存 | 以暫時的 debug 實驗程式於 2026-11-29 測試（YouTube 播放、喇叭輸出） |

## 已知限制
- 播放器只在開始播放時送出 session 廣播。若音樂已在播放時才啟動 SonicLibre，需暫停再播放一次才會套用。
- 系統只接受已分配的 session ID；以 `adb shell am broadcast` 送出任意 ID 會建立失敗（`Error: -3`）。測試請使用實際播放器。
- 廣播由前景服務 `EqualizerService` 接收；服務停止時不接收廣播、也不套用任何效果。沒有前景服務時，SonicLibre 在背景約 3 秒即被系統凍結而收不到廣播。
