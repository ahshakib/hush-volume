<p align="center">
  <img src="docs/hush.svg" width="76" alt="">
</p>
<h1 align="center">Hush Volume</h1>
<p align="center">
  <strong>Control Android volume from the edge of your screen.</strong><br>
  Tap, hold or slide to adjust media and calls, even if your volume keys are broken.
</p>

<p align="center">
  <a href="https://github.com/ahshakib/hush-volume/releases/download/v3.0.2/Hush-Volume-3.0.2.apk"><img src="docs/download.svg" width="286" alt="Download Hush Volume 3.0.2 APK"></a>
</p>
<p align="center">
  Android 8.0+ &nbsp;·&nbsp; 45 KB &nbsp;·&nbsp; Works offline &nbsp;·&nbsp; No ads<br>
  <a href="https://ahshakib.github.io/hush-volume/">Hush Volume for Android</a> &nbsp;·&nbsp;
  <a href="#installation">Installation</a> &nbsp;·&nbsp;
  <a href="#features">Features</a> &nbsp;·&nbsp;
  <a href="https://github.com/ahshakib/hush-volume/releases/tag/v3.0.2">Release notes</a>
</p>

## Screenshots

<p align="center">
  <a href="docs/controls.png"><img src="docs/controls.png" width="36%" alt="Media controls at 53%, with the waveform, mute, saved level and handle position settings"></a>
  &nbsp;&nbsp;
  <a href="docs/behavior.png"><img src="docs/behavior.png" width="36%" alt="Fine volume steps, slide sensitivity, hold speed, touch feedback and lock screen settings"></a>
</p>
<p align="center"><sub>Hush Volume 3.0.2 on a Redmi K30 5G. Tap either screenshot for a closer look.</sub></p>

## Installation

1. [Download the signed APK](https://github.com/ahshakib/hush-volume/releases/download/v3.0.2/Hush-Volume-3.0.2.apk) on your Android phone and open it from **Downloads**.
2. If Android prompts you, allow your browser or file manager to **Install unknown apps**. Tap **Install**. You can turn that permission off again afterward.
3. Open **Hush Volume** and select **Handle**. When prompted, allow **Display over other apps** for Hush, then return to the app.
4. Tap the top or bottom of the strip to test it. To use only the notification controls, choose **Buttons** and allow notifications.

**Updating?** Install over your existing copy to keep your settings. Android requires the same signing key for an in-place update.

<details>
<summary>Verify the APK download</summary>

Compare the SHA-256 digest of `Hush-Volume-3.0.2.apk` with the value below.

```text
8b6578dc0797a887a2d91047b84335f4820fdffabe5902e642cbf7fc77776bff
```

</details>

## Features

| Gesture | What happens |
| --- | --- |
| Tap **+** or **−** | Change one system level in **Fine** mode or about 5% in **Normal** mode. |
| Press and hold | Repeat after a short pause. Lift your finger to stop. |
| Slide up or down | Adjust volume continuously from the handle. |
| Swipe inward | Open the larger slider. Keep your finger down, slide vertically, then lift to close. |
| Tap or drag across the waveform | Set media or call volume directly inside Hush. |

- **Precise feedback.** See the percentage and the exact system level. A fine adjustment can change the level even when the rounded percentage stays the same.
- **One-handed setup.** Choose an edge, position, height and visibility. Widen the touch area without making the visible strip thicker.
- **Media shortcuts.** Mute and restore the previous level, or save a favorite. Check the saved percentage when switching to headphones.
- **Call controls.** Hush switches to call volume during calls. Mute and saved levels apply only to media.
- **Temporary hide.** Tap **Hide 10 min** to clear the unlocked screen. Choose **Show now** to bring the strip back early. Select **Off** to stop background controls.

## Lock screen and startup

Turn on **Behavior → Lock screen** to use the handle while the display is awake. Anyone holding the phone can then adjust volume without unlocking it. The handle disappears when the display turns off.

If Android hides the strip while locked, open **System status → Details → Set up lock handle**. In Android Accessibility, look under **Downloaded apps** or **Installed services** and enable **Hush lock handle**. You can disable it there at any time.

For automatic startup, enable **System status → Details → Start after reboot**. With the optional lock service enabled, Hush can wait for the first unlock and restore the handle as soon as Android makes your preferences available. Timing varies by device.

<details>
<summary>Redmi and Xiaomi setup on MIUI</summary>

- **Missing after restart** — Enable **Autostart** in Hush Volume’s system app info. Unlock the phone once after restarting.
- **Disappears in the background** — Open **Battery saver** for Hush and select **No restrictions**.
- **Removed by Clear all** — Open **Security → Settings → Boost speed → Lock apps** and protect Hush Volume.
- **Hidden over apps** — Check **Display pop-up windows** under **Other permissions**. Some system screens suppress overlays.

</details>

## Privacy

Hush stores preferences and saved levels on the device. It has no ads, analytics, internet permission, camera access or microphone access.

The regular handle uses **Display over other apps**. The optional accessibility service provides a window for the lock handle. It requests no accessibility events, screen contents, screenshots, gesture injection or key filtering. Only this service can wait for the first unlock. Preferences remain in credential-protected storage.

[Android permissions](AndroidManifest.xml) · [Accessibility configuration](res/xml/lock_handle.xml) · [Startup logic](src/LockHandle.java)

## Build from source

<details>
<summary>Build, sign and test the APK</summary>

Install Python 3.9+, JDK 17, Android SDK Platform 36 and Build Tools 36.1.0. Set `JAVA_HOME` and `ANDROID_HOME`, then run the following from the repository root.

```sh
python build.py
python test/hold.py
python test/audit.py
```

The build runs the JVM checks, compiles the app, aligns the APK and verifies its signature. Find the result at `build/Hush-Volume-3.0.2.apk`.

The first build creates a local signing key and password in `signing/` unless `HUSH_KEYS` points to an existing signing directory. Keep both files private. A build signed with a new key cannot update the published APK in place.

The hold test uses a simulated clock and audio service. The release audit checks the packaged manifest, accessibility configuration, file list, DEX types and signature.

</details>
