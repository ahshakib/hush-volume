# Hush Volume 3.0.2

Hush replaces damaged volume keys with an edge handle and notification buttons. It works offline and was tested on the Redmi K30 5G.

**[Download the signed Android APK](apk/Hush-Volume-3.0.2.apk)** using GitHub’s Download raw file button.

SHA-256 `8b6578dc0797a887a2d91047b84335f4820fdffabe5902e642cbf7fc77776bff`

## Faster startup on MIUI

With Handle, Lock screen and Start after reboot enabled, Hush can restore the strip at first unlock. Only the existing Hush lock handle service can run in Android Direct Boot. If the service is enabled, Android can prepare it before the first unlock. At that point it registers a temporary listener for the system unlock signal. It checks credential availability before reading preferences or requesting the controls, and unregisters the listener on unlock or service destruction.

If the lock service starts later, Hush checks the saved settings as soon as the service is created. The ordinary boot broadcast still works as a fallback. Buttons mode uses that broadcast. Turning off Start after reboot prevents automatic restoration at boot. Off stops all background volume controls. Disable the optional Hush lock handle service in Android Accessibility to prevent Android from binding it before unlock. App updates retain the 3.0 behavior of restoring enabled controls.

This update adds no permissions, alarms, polling, additional accessibility events or storage before first unlock. A startup log records the trigger and first edge draw without recording gestures, app usage or volume values.


## Everyday use

- Tap the upper end to raise volume or the lower end to reduce it. Fine moves one system level. Normal moves about 5%. The readout includes the exact level because multiple fine steps can share a percentage.
- Hold either end for 0.4 seconds to repeat. Release to stop. A repeat session ends at the volume limit, a blocked adjustment, an audio stream switch, or after roughly 6.5 seconds. The two large buttons inside Hush also support holding.
- Slide up or down to adjust. Swipe from the handle toward the center of the display, then slide up or down without lifting to use the expanded slider. Release to close it. The readout and expanded slider do not intercept touches.
- In the app, tap the waveform or drag horizontally. A vertical swipe scrolls the page. Mute stores the current media level and switches to Restore. Save level stores one preferred media level, which you can recall with Use or replace with Save. Review the displayed percentage before restoring, especially when using headphones. Saved levels are shared across audio outputs.
- Hush controls media volume and switches to call volume during calls. Mute and saved levels are limited to media.

## Controls and appearance

Choose Handle for the edge and notification buttons, Buttons for notifications alone, or Off to stop background controls. Hide 10 min pauses the unlocked handle only. Resume with Show now in Hush or in its unlocked notification. A service restart clears the temporary pause.

Appearance sets the side, position, visibility, height and touch width. Position 100% is the bottom. The default touch width is 28 dp. Reducing it to 21 dp restores the 2.4 touch width if it interferes with another app. The painted line stays narrow.

Behavior controls tap size, slide sensitivity, repeat, speed, optional touch feedback and the lock screen. Touch feedback starts off and respects the phone's haptic settings. No vibration permission is required.

## System status and MIUI

Open System status and choose Details to check display permission, notification access, lock service connection and Start after reboot. MIUI controls Autostart and Battery saver separately. The buttons open the system pages for review. Hush does not read private MIUI configuration or change those settings automatically.

- Enable Display over other apps for the regular handle.
- For the lit lock screen, turn on Lock screen. If MIUI hides the handle, use Set up lock handle, then Accessibility and Downloaded apps or Installed services. Enable Hush lock handle only if you want the optional lock overlay. You can disable the service from the same Android menu.
- Keep Start after reboot and MIUI Autostart enabled. Allow time after unlocking for MIUI to start Hush. Select No restrictions in Battery saver if necessary. MIUI's Security app has a Lock apps setting under Boost speed to protect Hush from Clear all.
- Some system windows suppress overlays. No control is displayed when the screen is off. There are no screen-off sensor gestures.

## Privacy and tradeoffs

Anyone holding the phone can change volume when the lit lock screen controls are enabled. The lock screen has no shortcut to presets, settings or unlocking. Hush leaves the Android keyguard in place. The 2.4 lock overlay mechanism, notification buttons, placement and minimum 65% lock visibility are retained.

Hush uses the system overlay permission and an optional accessibility service to draw the edge controls. Both are sensitive grants. The service requests no accessibility events, screen contents, screenshots, gesture synthesis, touch exploration, magnification or key filtering. Its event handler is empty. The volume controls respond to touches directed to their own views. Touches flagged as obscured are filtered on the app screen and handle. This protection cannot prevent every kind of deceptive overlay.

The app keeps preferences and saved media levels in private app storage. It has no ads, analytics, network permission, camera permission, audio capture or third-party SDK. The other manifest permissions support audio adjustment, the foreground service, notifications and restart. The edge service and boot receiver are private. Notification commands use explicit, immutable pending intents.

## Install and build

Install the signed APK over 2.4. Keep your existing installation to preserve preferences. Android requires the same signing key for an in-place update. Never share the signing key or password.

Use Python 3.9+, JDK 17, Android SDK Platform 36 and Build Tools 36.1.0. Set JAVA_HOME and ANDROID_HOME to the JDK and SDK directories. Run these commands from this folder.

    python build.py
    python test/hold.py
    python test/audit.py

The build runs JVM checks, compiles for Android 8.0 and newer, aligns the APK, signs it and verifies its signature. The output is build/Hush-Volume-3.0.2.apk. The first local build creates a key and password in signing/ unless HUSH_KEYS points to the existing private signing directory. A new key will produce a different signer. Keep signing material out of shared files. The source archive excludes it.

The hold test exercises the release controller against a simulated clock and audio service. The release audit reads the APK's signed manifest, accessibility metadata, file list and DEX type table. These targeted checks cannot establish that a build is free of all vulnerabilities.
