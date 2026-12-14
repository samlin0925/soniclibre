# SonicLibre user guide

[繁體中文](zh-TW.md)

SonicLibre is an equalizer that runs in the background: open it, shape the sound, then listen in your favorite apps as usual. No account, no ads, and it never goes online.

<p><img src="images/en/eq-drag.png" width="300" alt="Equalizer screen"> <img src="images/en/overlay-adjust.png" width="180" alt="Floating panel"></p>

## Adjust while you watch YouTube

**The floating window (floating panel) is one of the most important features of SonicLibre.** A small button stays at the edge of the screen. While you watch YouTube, follow navigation or use any other app, tap it to turn the equalizer on or off, change preset, or adjust bands, bass and treble **without leaving what is playing**, and hear the difference right away.

To turn it on: **Settings → Floating panel**, then allow "Display over other apps" when the system asks. See [Floating button and panel](#floating-button-and-panel) for how to use it.

> The equalizer reaches YouTube only through "All audio", so do the [listening check](#check-that-all-audio-works) first.

## Contents

1. [Quick start](#quick-start)
2. [Check that "All audio" works](#check-that-all-audio-works)
3. [Adjust the equalizer](#adjust-the-equalizer)
4. [Presets](#presets)
5. [Headphones and output devices](#headphones-and-output-devices)
6. [Floating button and panel](#floating-button-and-panel)
7. [Notification, Quick Settings and home screen widgets](#notification-quick-settings-and-home-screen-widgets)
8. [Keep SonicLibre running](#keep-soniclibre-running)
9. [Understand the status](#understand-the-status)
10. [Use it in a car](#use-it-in-a-car)
11. [FAQ](#faq)
12. [Privacy](#privacy)

---

## Quick start

1. **Install and open SonicLibre.** On Android 13 and later you are asked to allow notifications. Allow them to get quick controls in the notification shade (the equalizer works either way).
2. **Play music in any app**, such as Spotify, YouTube or a web page.
3. **Go back to SonicLibre and move a band or pick a preset.** The sound changes right away.
4. **Turn on the [floating panel](#floating-button-and-panel)** so you can adjust the sound on top of YouTube or any other app, without switching back to SonicLibre.

<p><img src="images/en/quickstart-1.png" width="300" alt="Equalizer screen on first launch, with the Check banner"></p>
<p><img src="images/en/quickstart-2.png" width="360" alt="SonicLibre notification with Turn off, Hide panel and Stop"></p>

Once opened, SonicLibre keeps running in the background and shows a notification. Switch to other apps and the equalizer stays on.

> The first time, the Equalizer screen says SonicLibre cannot tell whether your device really supports it. That is expected: do the check in the next section. You only need to do it once.

## Check that "All audio" works

By default SonicLibre applies the equalizer to **all audio**, so it works whatever app you play from. But Android phones come from many manufacturers, some devices ignore this, and the app cannot measure the result by itself (SonicLibre never records audio). So **you confirm it once by listening**.

1. Play music in any app, ideally a song with clear bass.
2. Tap **Check** in the banner on the Equalizer screen (or go to **Settings → Check all-audio support**).
3. Tap **Start**. For about 12 seconds the sound switches back and forth between strong bass and normal; the screen shows which one is playing.
4. Answer the question:
   - **Yes, I heard it** → confirmed. The banner goes away and the floating button turns teal.
   - **No difference** → this device does not support all audio. SonicLibre switches to apps that connect; see the [FAQ](#it-only-works-in-some-apps).

<p><img src="images/en/listening-1.png" width="260" alt="Listening check: explanation and Start"> <img src="images/en/listening-2.png" width="260" alt="Check running, showing the current sound"> <img src="images/en/listening-3.png" width="260" alt="The question after the check"></p>

The check changes the sound only for a moment; your settings are restored when it ends or is cancelled. A system update can change how the device handles effects, so SonicLibre may ask you to check again afterwards.

## Adjust the equalizer

<p><img src="images/en/eq-top.png" width="300" alt="Equalizer screen with callouts 1–4"> <img src="images/en/eq-bottom.png" width="270" alt="Lower part of the Equalizer screen with callouts 5–8"></p>

The numbers in the pictures match this table:

| # | Item | What it does |
|---|---|---|
| 1 | Equalizer switch | Turns it off for now; the sound goes back to normal and your settings are kept |
| 2 | Status and scope | For example "Applied to all audio". In "Only apps that connect" mode, tap **Details** to see connected apps |
| 3 | Preset | Pick a built-in or custom preset; **Save as…** saves the current sound as a new preset |
| 4 | Band sliders | Drag the **handle** up or down to change the level of that frequency, in dB |
| 5 | Reset to 0 dB | Puts every band back to 0 |
| 6 | Advanced | Band count (5 or 10), preamp, limiter |
| 7 | Tone and balance | Bass, treble and left/right balance; see [Tone and balance](#tone-and-balance) |
| 8 | Bass Boost / Virtualizer | Shown only when the device supports them |

### Band sliders

- **Hold the handle and drag it** up or down. Swiping along the track only scrolls the page, so scrolling never changes your settings by accident.
- After a change, **Undo** appears at the bottom of the screen.
- Bass is on the left, treble on the right. For clearer voices, raise the middle bands a little; for fuller bass, raise the one or two leftmost bands.
- When there are many bands on a narrow screen (for example in split screen), the band row scrolls sideways.

<p><img src="images/en/eq-drag.png" width="300" alt="After dragging the 500 Hz handle, the change and Undo appear at the bottom"></p>

### Advanced: bands, preamp, limiter

- **Bands**: 5 bands are easier, 10 bands give finer control. When you switch, the current curve is converted to the new bands, so the sound does not jump.
- **Preamp**: lowers the overall level first. **Lower the preamp when you boost several bands**, to avoid distortion.
- **Limiter**: holds the sound down when it gets too loud, to prevent clipping. Keep it on.

> On Android 8, and on devices without dynamics processing, SonicLibre uses the device's own equalizer: the device decides the number of bands, and there is no preamp or limiter. The screen then shows "Engine: Device equalizer".

### Bass Boost and Virtualizer

- **Bass Boost** makes the bass fuller, useful for small speakers and headphones.
- **Virtualizer** makes the sound feel wider and **works best with headphones**.
- When the device does not support them, they show "Not supported on this device". They are not part of presets, so switching presets leaves them as they are.

### Tone and balance

The **Tone and balance** card works like the knobs on an amplifier, on top of the band curve:

- **Bass** and **Treble** raise or lower the low and high end by up to 12 dB, in 0.5 dB steps. Bass mostly acts below about 150 Hz, treble above about 6 kHz, so voices stay as they are.
- **Balance** turns the other side down: drag towards **L** or **R**. All the way to one side silences the other.
- **Reset** puts all three back to the middle.
- They are not part of presets, so switching presets leaves them as they are.
- Balance needs a stereo output and the dynamics processing engine (Android 9 and later). Otherwise the card says it is not available. With the device's own equalizer, bass and treble are folded into its few bands, so they follow less precisely.
- Large boosts can distort; lower the **preamp** or keep the **limiter** on.

## Presets

Tap **Presets** in the bottom (or side) navigation.

<p><img src="images/en/presets-list.png" width="300" alt="Presets screen: built-in and custom presets"></p>

- **Apply**: tap any preset. Built-in presets: Flat, Normal, Bass Boost, Treble Boost, Vocal, Rock, Pop, Classical, Jazz, Dance, Acoustic, Podcast.
- **Save your own**: after adjusting the equalizer, tap **Save current** (Presets screen) or **Save as…** (Equalizer screen) and enter a name.
- **Change one**: if you adjust the bands after picking a preset, "(modified)" appears after its name. To save the changes into it, choose **Update with current EQ** in the preset's menu (⋮).
- **Rename or delete**: use a custom preset's menu (⋮). After deleting, tap **Undo** to get it back.

Custom presets keep the band curve and preamp only, not Bass Boost, Virtualizer or the limiter, so switching presets never turns those on or off by surprise.

### Back up and share presets

In **Settings → Preset backup**:

- **Export custom presets**: tick the presets you want, then **Save to file** (a `.json` preset file you can keep in cloud storage) or **Share** (send the file to another app). To share just one, use **Share** in its menu (⋮) on the Presets screen. The person receiving it saves the file and imports it as below.
- **Import custom presets** opens a preset file. If a name matches one you already have, choose **Keep both**, **Skip them** or **Replace mine with the imported ones**.

Preset files work across devices. If the two devices have a different number of bands, the curve is converted automatically.

<p><img src="images/en/export.png" width="280" alt="Export presets dialog: tick presets, then save to a file or share"> <img src="images/en/backup-conflict.png" width="280" alt="Choice shown when imported names already exist"></p>

## Headphones and output devices

### Headphone correction (AutoEq)

[AutoEq](https://autoeq.app) offers correction files for thousands of headphones that make them sound more neutral. SonicLibre can import these files **without internet access**: you download the file with your browser.

This is an **optional feature** and is off by default. You don't need it if you only play on the speaker of your phone, tablet or car head unit. To use it, turn on **Settings → Audio → Headphone correction (AutoEq)**; the **Headphone correction** card then appears on the Equalizer screen. Turning it off hides the card and bypasses the correction, but keeps the imported file, so turning it on again brings it back. Confirming an AutoEq file opened or shared from another app turns the feature on.

1. On the Equalizer screen, in the **Headphone correction** card, tap **Find files on autoeq.app**. Your browser opens the AutoEq website.
2. Select your headphones, choose the **Equalizer APO** parametric EQ format and download `ParametricEQ.txt`. `FixedBandEQ.txt` works too.
3. Import it in any of these ways:
   - Back in SonicLibre, tap **Import file** in the card and pick the downloaded file.
   - **Open** the file from your browser's download notification or a file manager, and choose SonicLibre.
   - **Share** the file to SonicLibre from another app.
   When the file comes from another app, SonicLibre first asks "Import headphone correction?". The sound changes only after you tap **Import**.
4. The card then shows the headphone name, the number of filters, the preamp, the **import date** and the **file date** (when the file's source provides one), with a switch to turn the correction off for a while.

<p><img src="images/en/correction.png" width="360" alt="Headphone correction card: the imported correction, its switch, Replace, Remove and Check for updates"></p>

### Check whether AutoEq has an update

SonicLibre has no internet access, so it cannot look up whether AutoEq updated the data for your headphones. Results for a given model rarely change, but AutoEq sometimes recalculates them all. To check:

1. Tap **Check for updates** in the card. Your browser opens autoeq.app.
2. Download the file for the same headphones again and import it in any of the ways above (it doesn't matter if the browser adds "(1)" to the file name).
3. SonicLibre compares it with the correction in use and tells you the result:

| Result | Meaning |
|---|---|
| No update: "…" is the same as the file in use | The sound doesn't change; the card notes the date as "Checked again: no update" |
| Updated "…". Preamp A → B. N filters changed. | AutoEq's data changed, and the new file is now in use |
| Replaced "A" with "B" | The file is for other headphones |

When the file comes from another app, the result is shown in the confirmation dialog first, and nothing is applied until you tap **Import**.

Good to know:

- The correction is applied **after your equalizer settings**. Switching presets or moving bands never overwrites it, so you can shape the corrected sound to your taste.
- Correction files usually include a negative preamp to prevent distortion, so the sound gets a little quieter. That is expected.
- When you change headphones, tap **Replace** to import the file for the other pair, or **Remove** when you no longer need it. With "Remember EQ for each output device" (below), each pair keeps its own correction.
- Without "Remember EQ for each output device", the correction also reaches the built-in speaker. While the speaker is playing, the card suggests turning that setting on so the correction is used with headphones only.
- Turning the equalizer off turns the correction off too.
- With the device's built-in equalizer (Android 8, or devices without dynamics processing) there are fewer bands, so the correction is approximate; the card says so.
- Only peak and shelf filters in the AutoEq / Equalizer APO format are accepted. If a file has an error, SonicLibre shows the line and applies nothing.

### Remember EQ for each output device

**Settings → Audio → Remember EQ for each output device** (off by default). When it is on, Bluetooth headphones, wired headphones, USB audio and the built-in speaker each keep their own:

- Band curve, preamp and selected preset
- Bass Boost and Virtualizer
- Bass, treble and balance
- Headphone correction

SonicLibre switches automatically when the output changes, and the Equalizer screen shows **Output:** with the current device. The first time you use a device, it starts with the settings you had before the switch; from then on, changes you make on that device belong to it.

The equalizer switch, limiter, number of bands and "Apply to" are shared by all devices.

- Bluetooth devices are told apart by name, so two different Bluetooth headphones can have their own settings. All wired headphones share one setting, and so does the built-in speaker.
- To delete devices you no longer use, tap **Settings → Forget other devices**. The current device keeps its settings.
- Phone calls (earpiece and Bluetooth calls) are not included; only media output is.

<p><img src="images/en/output.png" width="300" alt="The current output device at the top of the Equalizer screen"></p>

## Floating button and panel

The floating button stays on top of other apps, so you can change presets or fine-tune without going back to SonicLibre.

### Turn it on

1. Go to **Settings → Floating panel** and turn it on.
2. The first time, Android opens its "Display over other apps" settings. Allow SonicLibre there.
3. Go back to SonicLibre. The floating button appears at the edge of the screen.

### Use it

- **Tap** the button to open the quick panel: the equalizer switch and the current preset.
- **To change preset**, tap the button that shows the current preset name. A list opens inside the panel with the current preset ticked, and closes after you choose. The name ends with "(modified)" after you adjust bands by hand. Presets cannot be changed while the equalizer is off.
- Tap **Adjust (dB)** for the preamp, bands, tone and balance, Bass Boost and Virtualizer.
- Tap ✕, tap outside the panel or press Back to close it. The floating button stays on screen.
- **Drag** the button to move it anywhere along the left or right edge. It remembers the position.

<p><img src="images/en/overlay-collapsed.png" width="300" alt="Floating button at the edge of the screen"> <img src="images/en/overlay-quick.png" width="240" alt="Quick panel with the preset list open"> <img src="images/en/overlay-adjust.png" width="170" alt="Panel with Adjust (dB) expanded"></p>

### Hide it

- **Drag the button to the bottom center** of the screen. An ✕ appears there while you drag; when the button snaps onto it, let go. It works the same way as closing a picture-in-picture video.
- To show it again, tap **Show panel** in the notification, or turn on **Settings → Floating panel** again.

The button's color shows the current status; see [Understand the status](#understand-the-status).

## Notification, Quick Settings and home screen widgets

### Notification

While SonicLibre runs, it shows a notification with the current scope and three buttons:

| Button | What it does |
|---|---|
| **Turn on** / **Turn off** | Turns the equalizer on or off |
| **Show panel** / **Hide panel** | Shows or hides the floating button |
| **Stop** | Stops SonicLibre completely; the equalizer is no longer applied |

After you stop it, SonicLibre does not start by itself the next time you open it. Tap **Start** on the Equalizer screen or turn on **Settings → Run in background**.

### Quick Settings

Swipe down from the top of the screen to open Quick Settings, tap edit (the pencil), and drag **Equalizer** into place.

- **Tap** to turn the equalizer on or off. The small text below shows where it applies (for example "All audio" or "Not confirmed").
- When SonicLibre is stopped, a tap starts it with the equalizer on. If Android does not allow starting it from Quick Settings, SonicLibre opens instead.
- **Long-press** to open SonicLibre.

<p><img src="images/en/quicksettings.png" width="240" alt="The Equalizer tile in Quick Settings"></p>

### Home screen widgets

Long-press an empty spot on the home screen → Widgets → SonicLibre. There are two:

| Widget | Size | Contents |
|---|---|---|
| **Equalizer switch** | 2×1 | Equalizer on/off and where it applies |
| **Equalizer controls** | 4×2 | On/off, previous/next preset, floating panel button, status |

<p><img src="images/en/widgets.png" width="320" alt="Equalizer controls widget (4×2) on a home screen"></p>

When SonicLibre is stopped, tapping any widget control starts it. The widgets follow the system (wallpaper) colors.

## Keep SonicLibre running

Some phones close background apps to save battery. If the equalizer stops working after a while, open **Settings → Keep SonicLibre running** and follow the steps:

1. **Battery optimization**: tap **Open battery settings**, find SonicLibre in the list and choose "Don't optimize" (or "Unrestricted").
2. **Auto-start and background activity**: Xiaomi, Huawei, OPPO, vivo and similar phones have their own auto-start setting. Tap **Open auto-start settings** and allow SonicLibre.
3. On Xiaomi, Huawei and similar phones you can also **lock** SonicLibre in the recent apps screen.

<p><img src="images/en/keep-running.png" width="280" alt="The Keep SonicLibre running dialog"></p>

### Start after restart

**Settings → Start after restart** starts the equalizer when the device turns on, which is handy in a car. Keep in mind:

- Open SonicLibre **at least once** after installing it; Android does not start apps at boot before that.
- On a phone it starts **after you unlock it for the first time**.
- Some phones also need SonicLibre allowed in the auto-start setting above.

## Understand the status

### Floating button color

| Color | Meaning |
|---|---|
| Teal | Equalizer on and confirmed |
| Blue-gray | Applied to all audio but **not confirmed yet**. Do the [listening check](#check-that-all-audio-works) once |
| Gray | Equalizer off, SonicLibre stopped, or not applied to any audio right now |

<p><img src="images/overlay-colors.png" width="270" alt="The floating button in teal, blue-gray and gray"></p>

### Messages on the Equalizer screen

| You see | Meaning and what to do |
|---|---|
| Applied to all audio | Working normally |
| Applied to all audio · not confirmed | Tap **Check** and confirm it once by listening |
| Applied to Spotify (or another app) | "Apps that connect" mode; only that app is covered |
| Not connected to any app yet | "Apps that connect" mode and nothing is playing yet. **If music is already playing, pause and play it again** |
| Another app is controlling audio effects | Another equalizer or the manufacturer's sound effects (for example Dolby) are in use. SonicLibre reapplies your settings when they let go |
| This device does not support global audio effects | Only "Apps that connect" mode is available |
| SonicLibre is stopped | Tap **Start** |

For more detail, see **Settings → Connected apps and compatibility**.

### "All audio" or "Only apps that connect"

Choose in **Settings → Apply to**:

| | All audio (recommended) | Only apps that connect |
|---|---|---|
| Works with | Any app, including YouTube, browsers and games | Only players that announce their audio to equalizers (for example Spotify) |
| Notifications and ringtones | **Also** affected | Not affected |
| Keep in mind | Depends on the device; confirm it once | The player must start playing **after** SonicLibre has started |

If "All audio" does not work well on your device, conflicts with the manufacturer's sound effects, or you do not want ringtones to change, switch to "Only apps that connect".

## Use it in a car

SonicLibre works on **car head units that run regular Android**. The layout adapts to wide landscape screens. Android Auto and Android Automotive OS are not supported.

1. Head units usually have no Google Play, so install the APK directly; see [Install on an Android head unit in the README](../../README.md#install-on-an-android-head-unit-sideloading).
2. Open SonicLibre once and do the [listening check](#check-that-all-audio-works).
3. In **Settings**, turn on **Start after restart** and turn off battery optimization through **Keep SonicLibre running**. From then on the equalizer is on every time you start the car.

<p><img src="images/en/car.png" width="600" alt="Landscape head unit: bands on the left, switches, presets and advanced settings on the right"></p>

## FAQ

### I don't hear any change

- Check the banner on the Equalizer screen or the floating button color. If it says "not confirmed", do the [listening check](#check-that-all-audio-works).
- Try a big change on the leftmost bass band (for example +10 dB); it is the easiest to hear.
- The phone's own sound effects (for example Dolby) or another equalizer app may override SonicLibre. Try turning them off.

### It only works in some apps

You are in "Apps that connect" mode (your choice, or the device does not support all audio):

- Only players that announce their audio can connect. Many music players do (for example Spotify); some video and streaming apps do not (for example YouTube). This is an Android limitation.
- Some players connect only after you turn on "Equalizer", "Audio effects" or "Use system equalizer" in their own settings.
- If the music was playing before SonicLibre started, **pause and play it again**.

### It stops working after a while

The phone's battery saver closed SonicLibre. Follow [Keep SonicLibre running](#keep-soniclibre-running).

### The sound distorts or crackles

Lower **Advanced → Preamp** and make sure the **Limiter** is on. The more bands you raise, the lower the preamp should go.

### Notifications and ringtones sound different too

That is how "All audio" mode works. If you don't want that, choose **Only apps that connect** under **Settings → Apply to**.

### It asks me to check again after a system update

A system update can change how the device handles sound effects, so SonicLibre asks you to confirm again.

### Why does it need "Display over other apps"?

Only the floating button needs it; if you don't use the floating panel, you don't need to allow it. SonicLibre only shows its own button and never reads what other apps show.

### Can each app have its own preset?

No. SonicLibre applies one setting to all sound. In "Apps that connect" mode, all connected apps share the same setting too.

You can, however, use different settings for each **output device**, such as one for your Bluetooth headphones and one for the speaker. See [Remember EQ for each output device](#remember-eq-for-each-output-device).

### Does it record or listen to my music?

No. SonicLibre does not use the microphone and never records or reads the audio being played. That is exactly why it asks you to confirm the effect by ear.

### How do I report a problem?

Use **Settings → About SonicLibre → Contact and feedback** to email the developer, or open a [GitHub issue](https://github.com/samlin0925/soniclibre/issues). Please include your phone model and Android version.

## Privacy

- No internet permission; everything works offline on your device.
- Collects and sends no data. No ads, no tracking.
- No account needed.
- Settings and custom presets stay on your device.

For the full details, including what each permission is for, see the [privacy notice](../../PRIVACY.md) (in Traditional Chinese).
