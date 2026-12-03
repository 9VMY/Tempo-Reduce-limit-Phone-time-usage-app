# Tempo

A calm, pixel-style screen time app for Android: daily limits for apps, categories and websites, downtime, focus sessions, Shorts/Reels blocking and a daily goal, with Mochi the pixel cat. No account, no ads, no tracking.

![Tempo](screenshots/tempo_feature_1024x500.png)

<p>
<img src="screenshots/tempo_1_home.png" width="30%"> <img src="screenshots/tempo_2_block.png" width="30%"> <img src="screenshots/tempo_3_categories.png" width="30%">
</p>

**Download:** grab the latest APK from [Releases](../../releases/latest). Works best with Tempo Launcher.

# Tempo: screen time limits for Android

A minimal screen time app. Everything runs on the device: there's no account, no internet permission and no tracking.

## Install
1. Copy `Tempo.apk` to your phone and open it. Allow "Install unknown apps" for your file manager or browser if Android asks.
2. Play Protect may warn you about an app that uses accessibility. If it does, tap **More details → Install anyway**.
3. Open Tempo and follow the **Finish setting up** card on the Home tab:
   - **Usage access**: turn Tempo on.
   - **Accessibility**: Installed/Downloaded apps → Tempo → On.
     On Android 13 and later this switch is greyed out for sideloaded apps. Go to **App info → ⋮ (top right) → Allow restricted settings**, then try again.
   - **Notifications**: allow.
4. Recommended: App info → Battery → **Unrestricted**, so Android doesn't stop the blocker.

## Features
| Area | What it does |
|---|---|
| Home | Today's total against your daily goal, unlocks, comparison with the same time yesterday, downtime status, pause, weekly goal progress and top apps |
| Reports | Day view (hourly chart, categories, apps, websites) and week view (daily bars with a target line, change vs the previous week). Goes back 4 weeks |
| Limits | Per-app, per-category (Social, Games, Entertainment, News) and per-website limits, with separate weekday and weekend times |
| Blocks | Downtime schedule with day selection, YouTube Shorts block, always-blocked apps, blocked websites, Play Store install block list |
| Settings | Default action when a limit is reached (strict block, block with +5/+15 min, go home, or notify only), 5-minute warning, exempt apps, category overrides, weekly reduction target, PIN |
| PIN | Protects changes, pausing and extending. Optional tamper protection asks for the PIN before Tempo can be disabled or uninstalled through Settings |

## Limits of the approach
- Website tracking reads the address bar of Chrome, Firefox, Samsung Internet, Edge, Brave, Opera, Vivaldi, Kiwi and DuckDuckGo. Other browsers, and in-app browsers, aren't covered.
- YouTube Shorts and Play Store detection depend on those apps' screen layouts, which Google can change.
- Without a device-owner/MDM setup, no app can stop a determined person from removing it. Tamper protection plus a PIN makes that harder, but it isn't impossible.

## Build from source
Needs a JDK, `aapt2`, `dx`, `zipalign`, `apksigner` (Ubuntu: `apt install aapt apksigner dalvik-exchange zipalign`) and an API 34 `android.jar`:

```
SDK_JAR=/path/to/android-34.jar KEYSTORE=/path/to/tempo.jks KEY_PASS=... ./build.sh
```

The signing key (kept out of this repo). Keep it to sign updates that install over this version.

## 3.0
- Nothing-style redesign: Doto dot-matrix display font and Space Grotesk (both SIL Open Font License, see assets/fonts/OFL.txt), panels linked by animated rods, round dot-matrix display, dot charts and icons.
- Daily goal ("keep it under") replaces the weekly % reduction.
- New limit action: block without extensions (no extra time, even with the PIN or while paused).
- Limits → Categories lists every app in each category with a switch, plus Move.
- Fixed "by now yesterday": no longer falls back to yesterday's whole-day total, and in-app screen changes no longer cut sessions short.
- Build note: on Ubuntu the dx tool is called `dalvik-exchange` (build.sh uses that name).
