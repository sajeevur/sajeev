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

---

# Mail Groups (Gmail cleaner)

A second app in this repo (`mail/`): a Gmail client that **groups every email by sender address** (or by domain),
biggest piles first, so junk can be cleared a whole sender at a time.

- Folders: **Inbox**, **Spam**, **All mail**. Sort by most emails, newest, unread or A–Z; search.
- Tap a sender to see all their emails; tap one to read it (remote images/trackers blocked until you tap *Show images*).
- Select one or many senders (tap the round avatar or long-press), then:
  - **Delete** – moves all their emails to Gmail's Trash (recoverable for 30 days).
  - **Archive** – removes them from the Inbox (still in All mail).
  - **Unsubscribe** – uses the sender's own unsubscribe link (one-click, an "unsubscribe" email, or their web page), then offers to delete what's left.
  - **Block** – deletes them now and moves new mail from them to Trash every time the app refreshes.
  - **Mark read**, and **Not spam** in the Spam folder.

## Sign in
Google needs an **app password** for this (your normal password won't work):
1. Turn on 2-Step Verification for your Google account.
2. Open <https://myaccount.google.com/apppasswords>, create one named "Mail Groups", copy the 16 letters.
3. Gmail → Settings → See all settings → Forwarding and POP/IMAP → **Enable IMAP**.

The password is stored encrypted on the phone (Android Keystore). The app only talks to `imap.gmail.com` / `smtp.gmail.com`
(and to a sender's unsubscribe link when you tap Unsubscribe).

## Get the APK
Same as Firewall: Actions → latest "Build APK" run → `mailgroups-apk`, or `MailGroups.apk` in the **latest** release.
