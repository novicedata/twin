# Data and permissions

Twin stores settings, Home layout, widget placement, and selected wallpaper locally. It has no account system, advertising, analytics SDK, or automatic crash reporting.

## Data used on your device

- Installed app names, icons, launch activities, and eligible work-profile entries populate Home and the App Library.
- Widget providers control their content, accounts, and network activity; Android hosts their widgets.
- Battery, Wi-Fi, cellular signal, and airplane-mode readings populate the Home status bar while visible. Signal display does not require location access.
- Selecting a photo creates a local preview. Apply commits it; cancel preserves the previous background. Android's picker grants access to chosen images only.
- Sunrise/sunset appearance stores coordinates you enter or explicitly request through approximate location. Times are calculated locally. There is no background location tracking, and Clear location removes the stored coordinates.

## Optional access

The “Twin gestures & overlays” accessibility service opens notifications or Quick Settings in response to your gesture. It can also display navigation buttons over other apps and perform Home. When you ask for one, it runs the other Android global actions too: Back, Recents, lock screen, screenshot, the power menu, split screen, play/pause, closing the shade and the accessibility All Apps menu. It cannot retrieve window contents or perform gesture injection and unsubscribes from accessibility events when connected. You can disable it in Android Accessibility settings and continue using the launcher. One exception: when Twin’s panels open over another app and Blur is on, it takes a single screenshot only to blur it behind the panel. The picture is shrunk at once, kept in memory, never saved, logged or sent, and dropped when the panel closes; setting Blur to zero or turning on Reduce Transparency stops it.

Notification access (optional) lets Twin count badges, display small notification icons and show notification
counts. The listener processes active notifications locally and clears its in-memory list when access ends.
Android handles opening, replying to and dismissing notifications.

Contacts (optional) are searched locally from Spotlight. Choosing Message passes the selected number or
email to your messaging app. Usage access lets Twin use Android’s app usage history for suggestions and
recent app dots. Twin also remembers launches from Home and learns how quickly you fold and unfold the
phone to time the animation. These records stay on your device.

Android controls widget-binding approval and Home-app selection. Providers can require separate setup or permissions.

## Google and other apps

Discover and Google search use the installed Google app. Apps, search results, articles, and widgets may use their providers' network services and accounts. Those apps' policies and settings apply; Twin does not proxy their traffic or collect their content.

## Export, reports, and removal

**Backup** (Settings › General › Backup) saves a JSON file to Download/Twin or a location you select.
It can contain app identifiers, folder names, profile metadata, settings, custom icon pictures and layout details.
Review it before sharing. Restore shows a review before applying the backup.

**Software Update** (Settings › General › Software Update) checks public release information on GitHub when you
tap Check for Updates. Update Now and Update Tonight download the selected APK and checksums from GitHub.
Twin verifies the checksum, package and signing key locally before handing the file to Android’s installer.
Update Tonight waits for the phone to be idle and charging and can ask you to confirm the installation by notification.

**Crash reports and performance recordings** are available in Settings › General › Advanced. Twin keeps recent
problem reports on your device. They can include the phone model, screen settings, recent Twin events and crash
or freeze details. Shared diagnostics also include Twin’s recent log lines. Performance recording starts on request.

**Report a Bug** (Settings › General › Help) lets you share diagnostics by email, with up to three screenshots
you pick. If you choose GitHub, Twin copies diagnostics to the clipboard and opens the bug form with a short
summary in the URL. GitHub receives that summary when the browser opens the page. It may include your Twin
and Android versions, phone model, screen details, recent Twin events and part of the latest crash report.
You decide whether to submit the issue. Review screenshots and logs for personal information before sharing.

Uninstalling or clearing storage removes Twin's local settings, photos, and widget bindings. Exported files remain where you saved them. Android and device vendors may provide their own diagnostics independently of Twin.

## Banking apps and the gestures service

If you turn on Smart clock ink (a second accessibility service, off until you do), Twin takes a picture of your Home screen while it is in front, measures the part under the Big Clock to choose light or dark text, and throws the picture away at once. Only a few brightness numbers stay in memory. Nothing is saved or sent, and it only happens while Twin's Home is in front. Anything drawn on top of Home at that moment, such as a floating window, can be in the picture.

Some banking apps refuse to run while any accessibility service is enabled, Twin's included. That is their own
check against screen-reading malware, and nothing Twin can change from its side: Android doesn't let an app say
"I only use this for gestures."

Twin’s gestures service is optional. Turning it off disables the pull-down gestures, Big Buttons and
system actions that use the service. You can turn it off in Android Settings › Accessibility › Installed apps.
