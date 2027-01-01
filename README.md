# Firewall (no root)

A simple per-app firewall for Android (tested target: Motorola Edge 70 Fusion, Android 14/15).

- Block any app's internet separately on **Wi-Fi** and **mobile data**.
- No root, no ads, no tracking: it never sends your data anywhere. Firewall itself goes online for trace route, when you run it, and for Android's own test of your Private DNS server. With "Block connections without VPN" on, it also passes the traffic of allowed apps on, unchanged.
- Blocked apps are routed into a local VPN tunnel where their traffic is dropped; other apps are untouched.
- Leak-proof with Android's **Always-on VPN** and **Block connections without VPN**: blocked apps stay offline even while Firewall starts, updates, restarts or changes rules.

## Get the APK
Every push runs GitHub Actions → open the **Actions** tab → latest "Build Launcher APK" run → download `firewall-apk`.
Unzip, copy the `.apk` to the phone, open it and allow "Install unknown apps".

## Use
1. Open Firewall, turn on the switch, accept the VPN prompt.
2. Tick **Wi-Fi** / **Data** for apps you want to block.
3. Recommended: Settings → Network & internet → VPN → ⚙ Firewall → turn on **Always-on VPN** and **Block connections without VPN**.
   Allowed apps then go through Firewall, which uses a little more battery. If a bank or video app refuses to work that way, turn the second switch off.
   With it on, no app has internet while Firewall is off.
4. Moto battery tip: Settings → Apps → Firewall → Battery → **Unrestricted**.

Note: Android allows only one VPN at a time, so this can't run alongside another VPN app.

## Credits
Country flags use offline IP geolocation by [DB-IP](https://db-ip.com) (CC BY 4.0), bundled at build time.

---

# Launcher

A fast, private home screen (same repo, separate `launcher/` project). Built for the Motorola Edge 70 Fusion; works on any Android 12+ phone.
No ads, no tracking, **no internet permission**, about 350 KB.

**Look & feel**
- Glass design over your wallpaper; the app drawer **follows your finger** with spring physics and **blurs the wallpaper** behind it.
- Big clock and date (tap the clock for alarms, the date for your calendar), home apps near your thumb, a dock with up to 5 apps.
- Instant search (typos in the middle, initials like `gm` → Google Maps, accents ignored). Press Enter to open the top hit, or search the web.
- A–Z rail with a letter bubble and haptic ticks. Grid columns, icon size (up to 96 dp), labels, blur, drawer/home darkness and dock glass are all adjustable.
- Search bar at the **bottom** (default, results grow up from your thumb), top, or hidden.
- Blur: Launcher blurs the wallpaper itself, so it works even where Android's window blur is off. On Android 13+ this needs Settings → *Allow wallpaper access for blur* (Android calls it "All files access"; it is only used to read the wallpaper). Without it you get a frosted tint. Live wallpapers can't be blurred.

**Make it yours** (all drawn by Launcher itself; no icon packs or downloads)
- **Icons**: 11 shapes (system, circle, squircle, rounded square with corner slider, square, teardrop, hexagon, octagon, pebble, flower, leaf), styles (original, Android themed, Launcher's own built-in icon set in Material You / dark / glass / colourful, monochrome), background, border, shadow, padding, live preview.
- **Built-in icon set**: 75 icons matched to apps automatically (banks, UPI, shopping, trains, AI apps…). Long-press any app → *Edit icon & name* to pick another icon, rename it, or give it its own shape.
- **App names**: font, weight, size, colour, shadow, one or two lines; on/off separately for home, drawer and dock.
- **Clock & date**: digital, analogue (minimal / ticks / numbers), stacked, words or off; font, weight, size, colour, position, date format, 12/24 h, seconds, next alarm and battery, live preview.
- **Backup**: export / import all settings to a file (PIN never included).

**Gestures**: swipe up = all apps · swipe down = notifications · double-tap = lock screen · long-press empty space = menu · long-press an app = app shortcuts and options.

**Privacy & protection**
- **Hide apps**: long-press → *Hide app*. To see them: long-press the ⚙ in the app drawer (asks for your fingerprint/PIN).
- **Lock apps**: long-press → *Lock app*. Opening it asks for your fingerprint, face or PIN. With the accessibility service on, it is locked **everywhere** (recents, notifications, links), not only from the launcher.
- **Hide apps on a schedule**: Settings → *Hide apps on a schedule* → *New app group*. Choose the apps once (e.g. "Social"), add one or more times and days (e.g. 09:00–17:00 Mon–Fri, overnight works too). During those times the whole group disappears from home, dock, drawer and search; it still shows in the hidden-apps vault. Editing a group needs your fingerprint/PIN.
- **Protect settings**, **lock home layout** (no changes without your fingerprint), choose when apps re-lock, and **uninstall protection**.
- Uses your phone's fingerprint/PIN. If the phone has no screen lock, you set a Launcher PIN instead.

## Install
1. Actions tab → latest "Build Launcher APK" run → download `launcher-apk` (or the **Launcher (latest build)** release → `Launcher.apk`).
2. Open the APK on the phone and allow "Install unknown apps".
3. Press Home → choose **Launcher** → **Always**, or Android Settings → Apps → Default apps → Home app → **Launcher**. The launcher has no app-drawer icon; open its settings from a home-screen long-press, the gear in the drawer, or the gear next to Launcher in Default apps → Home app.
4. Optional (for app lock everywhere, double-tap lock and swipe-down): Settings → Accessibility → Launcher → On.
   If it is greyed out: Settings → Apps → Launcher → ⋮ → *Allow restricted settings* first.
5. Moto tip: Settings → Apps → Launcher → Battery → **Unrestricted** keeps it instant.

To go back to the Moto launcher: Settings → Apps → Default apps → Home app.
