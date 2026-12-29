# EdgeSwipe

**English** | [日本語](README.ja.md)

A small Android app for going back, going home, opening recent apps and more by swiping from the left, right and bottom edges of the screen.
When enabled in LSPosed, it can also hide the navigation bar.

The app itself is currently in Japanese only. Japanese labels are shown in parentheses where you need them.

## Why

On Xiaomi's HyperOS, setting a third-party launcher as the default home app disables the built-in full-screen gestures and leaves you with the three-button navigation bar.

EdgeSwipe brings back swipe navigation and the full screen while you keep the launcher you like.

## Requirements

**Swipe gestures**

- Android 13 or later. Root is not required.

**Hiding the navigation bar**

You also need all three of these:

1. **A rooted device**, using Magisk, KernelSU or similar.
2. **Zygisk**, either built into Magisk or from a module such as Zygisk Next.
3. **An Xposed framework**: [LSPosed](https://github.com/LSPosed/LSPosed), or [Vector](https://github.com/JingMatrix/Vector), which also runs on Zygisk. Both are called LSPosed below.

**Tested on**

Only one setup: Xiaomi 15 (HyperOS 3, Android 16) with Magisk, Zygisk Next and Vector 2.2. Whether it works on anything other than HyperOS is unknown.

## Getting started

1. Download the APK from [Releases](https://github.com/JunMuraKami/EdgeSwipe/releases/latest) and install it.
2. Turn on EdgeSwipe in the system's Accessibility settings. If Android blocks this as a restricted setting, allow it from the menu on the App info screen.
3. Check that the swipes work.
4. Edit Quick Settings and add the EdgeSwipe tile. You will need it [if EdgeSwipe stops working](#if-edgeswipe-stops-working).
5. Recommended: on EdgeSwipe's App info screen, change these two settings so that the system is less likely to stop it in the background.
   - **Autostart:** on
   - **Battery saver:** no restrictions

Names and locations of these settings may differ slightly between devices and versions.

### Hiding the navigation bar

Make sure the swipes work before you set this up.

1. Enable EdgeSwipe in LSPosed and select System UI (`com.android.systemui`) as its scope.
2. Reboot the device.
3. Check that the bar is gone. You can switch it on or off at any time with "Hide the navigation bar" (ナビゲーションバーを隠す) in EdgeSwipe's settings.

- The bar is hidden only while EdgeSwipe is running. If EdgeSwipe stops, the bar comes back after a few seconds.
- If another module is already hiding the bar, disable that module first.
- On System UI versions that are not supported, the bar simply stays as it was.
- You can also keep the bar. If swipes from the bottom edge get in the way of its buttons, set every bottom-edge action to "None" (なし) in the settings.

**How it works**

System UI decides the size of the navigation bar and draws it. EdgeSwipe uses LSPosed to hook into that step and sets both the bar's thickness and the space reserved for it in apps to 0.

Only the running System UI is changed. No system files are modified. To undo it, disable EdgeSwipe in LSPosed and reboot.

## Gestures

The gestures are designed to feel close to HyperOS's own full-screen gestures. Swipe in from the left or right edge to go back, flick up from the bottom edge to go home, pull up and hold to open recent apps, and swipe sideways along the bottom edge to switch to the previous app. The black wave and arrow at the left and right edges also resemble the originals.

They are not identical. When you swipe up from the bottom, a wave and an icon appear instead of the app window shrinking with your finger. Long swipes from the left and right edges open Quick Settings and notifications.

These are the default actions:

| Edge | Short swipe | Long swipe, then hold briefly | Swipe sideways |
|---|---|---|---|
| Left, lower part | Back | Quick Settings | - |
| Right, lower part | Back | Notifications | - |
| Bottom | Home | Recent apps | Previous app |

- As you swipe, a black wave extends from the edge, and an arrow or icon shows the action that will run when you let go. If you let go before it appears, nothing happens.
- Gestures are off while the device is locked.
- In full-screen apps, the first swipe does nothing, to prevent accidental touches. Swipe again within 2.5 seconds to run the action.
- While the keyboard is open, the left and right swipe areas move above it.

## Settings

Open the app, or touch and hold the Quick Settings tile. While the settings screen is open, the areas that respond to swipes are shown in color.

- **Actions:** assign None, Home, Back, Recent apps, Previous app, Notifications, Quick Settings or Lock screen to each gesture.
- **Sensitivity:** set the swipe distance and time separately for the left, right and bottom edges.
- **Swipe areas:** set the thickness, length and position separately for each edge. If every action on an edge is set to None, its swipe area is removed.

## If EdgeSwipe stops working

Tap the EdgeSwipe tile in Quick Settings to start it again.
If it keeps stopping, check the autostart and battery settings in [Getting started](#getting-started).

To start it with a single tap, grant this permission once from a computer. Without it, the tile opens the Accessibility settings instead.

```shell
adb shell pm grant org.edgeswipe android.permission.WRITE_SECURE_SETTINGS
```

## Privacy

- EdgeSwipe does not read text or other content on the screen. It only checks where the keyboard is and which app is in front.
- App names are kept in memory only, to open the previous app. They are never saved or sent.
- It has no internet permission.
- The only system settings it changes are the Accessibility settings, when you start it from the Quick Settings tile.

## Building

EdgeSwipe is written in plain Java and bundles no third-party libraries. You need the Android SDK (API 36, Build Tools 36.0.0), JDK 17 and Python. The build script currently supports Windows only.

Set `ANDROID_SDK` and `ANDROID_JDK` to their locations and run `python build.py`. It runs the tests, builds and signs the app, and writes `out/edgeswipe.apk`.

The first build creates a signing key in `signing/`. Keep it, because updates must be signed with the same key, and never commit it.

## License

[MIT](LICENSE)
