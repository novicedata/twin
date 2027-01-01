# What Twin asks for, and why

A launcher sees a lot of your phone, so here is every permission Twin declares, what uses it, and what happens if you
say no. You can check this list against `app/src/main/AndroidManifest.xml`; nothing is hidden behind a marketing word.

**Most of these are optional.** Twin's Home screen works with none of them granted.

| Permission | What it's for | If you don't grant it |
|---|---|---|
| `INTERNET`, `ACCESS_NETWORK_STATE` | Software Update checks GitHub and downloads updates on request. Device Status and Control Center show the network connection (`SoftwareUpdate.kt`, `DeviceStatus.kt`) | Android grants both with the app |
| `POST_NOTIFICATIONS` | Android may need your confirmation for an installation you requested with Update Tonight (`SoftwareUpdate.kt`) | If Android needs confirmation while Twin is in the background, open Software Update and tap Check for Updates, then Update Now |
| `PACKAGE_USAGE_STATS` | App suggestions, sorting and recent app dots in the dock (`Suggestions.kt`, `RecentUse.kt`) | Twin can still use launches from Home for suggestions. Recent app dots are off |
| `MANAGE_EXTERNAL_STORAGE` | Only Duet's Wallpaper blur (Duet settings, with Duo Clip and Android's wallpaper): Android lets an app read the phone's wallpaper image only with All files access, and Twin reads nothing else with it. It reads the wallpaper to blur it with the fold, keeps nothing and sends nothing (`PhoneWallpaperCopy.kt`). You grant it on a separate system screen | Duo Clip still darkens the wallpaper but cannot blur it; choosing Twin background in Wallpaper blurs without it |
| `READ_CONTACTS` | People in Spotlight search (`Spotlight.kt`) | Search covers apps and settings only |
| `ACCESS_COARSE_LOCATION` | Switching the appearance between light and dark at your local sunrise and sunset, if you pick that (`MainActivity.kt`) | Twin follows the system light/dark setting |
| `ACCESS_WIFI_STATE` | Whether Wi-Fi is connected, and its signal, in the status area and Control Center (`DeviceStatus.kt`). The network's name needs `ACCESS_FINE_LOCATION`, below | Nothing to grant: Android gives it with the app, no prompt |
| `ACCESS_FINE_LOCATION` | Showing the Wi-Fi network's name under the Wi-Fi mark and in Connectivity (`DeviceStatus.kt`). Android gives a network name only to apps with precise location, so the only place Twin asks is Settings › Notifications & Control Center › Show Wi-Fi network name. Twin reads just the name, once per network, and never your position; the name stays on the phone | The rail and Connectivity say Wi-Fi, as before |
| `ACCESS_NOTIFICATION_POLICY` | Turning Do Not Disturb on and off with a Focus, the Do Not Disturb control in Control Center, and the Do Not Disturb actions (`Focus.kt`, `TopPanels.kt`, `TwinActions.kt`). You grant it on Android's Do Not Disturb access screen | Focus changes everything except Do Not Disturb, the Control Center button opens that access screen, and the actions don't run |
| `WRITE_SETTINGS` | The brightness slider, rotation lock and screen timeout in Control Center (`TopPanels.kt`) | Those three controls are off |
| `WRITE_SECURE_SETTINGS` | The Night Light tile switches Night Light directly if you granted access with `adb shell pm grant` (`TopPanels.kt`) | The tile opens Android’s Night Light settings |
| `USE_BIOMETRIC` | Unlocking Hidden Apps with your fingerprint or face, or your screen lock (`CustomizationSheet.kt`). On a phone with no screen lock there is nothing to ask, so Hidden Apps opens straight away | Nothing to grant: Android gives it with the app, no prompt |
| `REQUEST_DELETE_PACKAGES` | Delete App (an app's menu › Remove App, or Delete App in the App Library) asks Android to uninstall that app (`AppRemoval.kt`). Android shows its own "uninstall?" confirmation every time, and nothing is deleted without it. Granted with the app, no prompt | Nothing to grant: without it, delete apps from Android's Settings |
| `REQUEST_INSTALL_PACKAGES`, `UPDATE_PACKAGES_WITHOUT_USER_ACTION` | Installing a Twin update you asked for (`SoftwareUpdate.kt`) | Update the APK yourself |
| `BIND_APPWIDGET` | Declared the way launchers do. Android never grants it to an app like Twin: adding a widget still asks you each time (`WidgetController.kt`) | No difference |
| `com.sec.android.provider.badge.permission.READ` | Reading Samsung's badge warehouse — the per-app unread total the app itself writes there, the number One UI draws on its icon — so a badge can say what the app says instead of what is still sitting in the notification shade (`SamsungBadges.kt`). Only the count is read, never a notification's content, and nothing is written | Badges fall back to the shade's tally exactly as before |

**Notification access** lets Twin show app badges, notification icons on the side rail and the notification
count on small screens. Android’s own notification shade handles opening and dismissing notifications.
The listener clears its in-memory list when access ends (`Island.kt`).

**Twin’s accessibility service** (`SystemShadeAccessibilityService`) lets gestures open Android’s system panels.
It handles navigation buttons and system actions such as Back, Home, Recents, lock and screenshot when requested.
It observes no events, cannot read other apps’ window contents and cannot tap or type for you
(`SystemShadeController.kt`, `system_shade_accessibility_service.xml`).
It does hold Android's `canTakeScreenshot` capability, and a screenshot is of the whole display, not only Twin's own windows.
Twin asks for one in a single case: Twin's panels open over another app, Blur is on, Reduce Transparency is off, and the phone does not blur windows itself (One UI
turns that off). The picture behind the panels is then taken before the panel appears, shrunk at once to a few hundred pixels and blurred (`FrostBlur.kt`), and the
full-size picture is dropped as soon as it has been shrunk. The small blurred picture is shown behind the panels, kept only in memory, never saved, logged or sent, and
let go of when the panels close (`EverywhereOverlay.kt`). Settings › Blur at zero, or Reduce Transparency, stops it, and without it the panels sit on Twin's frosted
glass instead. Without the service, actions that need it are unavailable. Two launchable entries, Twin Notification Shade and Twin Quick Settings
(`ShadeShortcutNotifications` and `ShadeShortcutQuickSettings`), use the same service so a button or gesture action on your phone that opens an app can pull the
shade down over another app; they ask for nothing new, show nothing, and do nothing without the service.

**Twin's Smart clock ink service** (`SmartInkService`, a second accessibility service, off until you turn it on in Android Settings ›
Accessibility) can take a picture of the screen, and does nothing else: it observes no events, cannot inspect windows and
cannot tap or type. Twin uses it only when Android's own wallpaper is behind Home, to choose light or dark text for the Big
Clock from what is really behind it, and only while Twin's Home is in front. The picture is measured under the clock and
thrown away at once, at most one every two seconds; only a few brightness numbers are kept in memory, nothing is saved or
sent (`SmartInkService.kt`, `SmartClockInk.kt`). It is a separate switch from the gestures service above. Both hold the
screenshot capability; the gestures service uses its own only for the panel blur described there. Without it, the clock's text color comes from Android's wallpaper colors, as before.

**Digital assistant** lets the side key open Twin’s assistant picker or the search tool you chose
(`AssistPickerActivity.kt`, `TwinVoiceInteraction.kt`). You can leave your current assistant selected.

**Banking and payment apps** sometimes warn you, refuse to open, or ask you to turn off accessibility services while
any accessibility service is on, whichever app it belongs to. That is the bank's own fraud check, and it cannot tell a
service that reads nothing from one that reads everything. If a bank app does it, turning Twin's service off in
Android Settings › Accessibility is safe: Twin keeps working, and you can turn it back on afterwards.

## Network and reports

- Twin has no ads, analytics, tracking or accounts.
- Software Update contacts GitHub over HTTPS when you check for updates or request a download.
  Update Tonight downloads the selected version now and schedules its installation for idle charging.
- Contacts and notifications are read on the phone. Crash reports stay on the phone until you choose to share
  them. See [PRIVACY.md](PRIVACY.md) for what Report a Bug includes.

## Checking a build yourself

Every release lists the APK's SHA-256. To check the file you downloaded:

```bash
shasum -a 256 Twin-<version>.apk
```

Every release is signed with the same key, and its SHA-256 is on [foliolauncher.com/download](https://foliolauncher.com/download/)
(some releases also attach it as `signing-certificate.txt`), so you can check it's the key that signed the last one.
Android won't let a build signed by anyone else update the Twin you already have.

An unsigned or sideloaded launcher deserves suspicion. If anything here doesn't match what you see in the code, please
[open an issue](https://github.com/McCal-Codes/folio/issues/new). That's a bug worth fixing.
