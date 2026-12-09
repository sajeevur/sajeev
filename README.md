# Firewall (no root)

A simple per-app firewall for Android (tested target: Motorola Edge 70 Fusion, Android 14/15).

- Block any app's internet separately on **Wi-Fi** and **mobile data**.
- No root, no ads, no internet permission: it never sends your data anywhere.
- Blocked apps are routed into a local VPN tunnel where their traffic is dropped; other apps are untouched.
- Restarts after reboot; supports Android's **Always-on VPN**.

## Get the APK
Every push runs GitHub Actions → open the **Actions** tab → latest "Build APK" run → download `firewall-apk`.
Unzip, copy the `.apk` to the phone, open it and allow "Install unknown apps".

## Use
1. Open Firewall, turn on the switch, accept the VPN prompt.
2. Tick **Wi-Fi** / **Data** for apps you want to block.
3. Recommended: Settings → Network & internet → VPN → ⚙ Firewall → turn on **Always-on VPN**.
   Do **not** turn on "Block connections without VPN" (that would cut off every non-blocked app).
4. Moto battery tip: Settings → Apps → Firewall → Battery → **Unrestricted**.

Note: Android allows only one VPN at a time, so this can't run alongside another VPN app.

## Credits
Country flags use offline IP geolocation by [DB-IP](https://db-ip.com) (CC BY 4.0), bundled at build time.
