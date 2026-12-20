# Trip & Fuel (Cordova, Android 8 to latest)

## Build

1. Copy your HTML file to `www/index.html`.
2. Pick one:
   - **Easiest (no installs):** upload this folder to a GitHub repo. The *Build APK* action
     (Actions tab) builds `app-debug.apk` and you download it from the run's Artifacts.
   - **On your PC:** install Node 18+, JDK 17 and Android Studio (for the SDK), then run `./setup.sh`.
     APK: `platforms/android/app/build/outputs/apk/debug/app-debug.apk`

Install the APK on the phone (allow "install unknown apps").

## First run
- Allow **Location** and **Notifications** when asked.
- When you press **Start**, you are asked once to allow "unrestricted battery". Choose Allow.
- Long-press the home screen > Widgets > **Trip & Fuel** for the fuel/range widget.

## What runs where
| Feature | How |
|---|---|
| GPS in background / screen off | Native GPS + a foreground service (type `location`) |
| Not killed | Foreground service, partial wake lock, battery exemption request |
| Lock screen | Ongoing notification (public): km left, ETA, fuel, range, next turn; app also shows over the lock screen while navigating |
| Home-screen widget | Fuel, range, km left (Android has no lock-screen widgets since 5.0) |
| Voice | Android native TextToSpeech, ducks music |
| Back button | Sends the app to the background (keeps navigating) |

Android 8 = API 26 (min). Targets the newest API that cordova-android 15 supports.

## Notes
- Xiaomi/Oppo/Vivo/Huawei/Samsung: also set the app to "No restrictions" / "Autostart" in the phone's battery settings.
- OpenStreetMap's public tile server limits bulk downloads; the offline-map feature may be blocked. Consider your own tile source for release.
- If you swipe the app away from Recents, navigation stops (by design).
