# Mail (Gmail only)

An Android Gmail app that **groups every email by sender address** (or by domain), biggest piles first,
so junk can be cleared a whole sender at a time. Separate app from Firewall: own package (`com.sajeev.mail`),
own build, own signing key, own release.

- Folders: **Inbox**, **Spam**, **All mail**. Sort by most emails, newest, unread or A–Z; search.
- Tap a sender to see all their emails; tap one to read it (remote images/trackers blocked until you tap *Show images*).
- Select one or many senders (tap the round avatar or long-press), then:
  - **Delete** – moves all their emails to Gmail's Trash (recoverable for 30 days).
  - **Archive** – removes them from the Inbox (still in All mail).
  - **Unsubscribe** – uses the sender's own unsubscribe link (one-click, an "unsubscribe" email, or their web page), then offers to delete what's left.
  - **Block** – deletes them now and moves new mail from them to Trash every time the app refreshes.
  - **Mark read**, and **Not spam** in the Spam folder.

## Sign in
**Sign in with Google** (like other mail apps): Google's own account picker and "Allow" screen, no password in the app.
It uses a short-lived Google access token for Gmail's IMAP/SMTP (scope `https://mail.google.com/`).

Because Mail is a private app, it must be registered once in *your* Google Cloud project:
1. <https://console.cloud.google.com> → create a project named "Mail".
2. **APIs & Services → OAuth consent screen** (Google Auth Platform) → Get started: app name "Mail", your email,
   audience **External**, finish. Then **Audience → Publish app** (otherwise Google asks you to sign in again every 7 days;
   if publishing is refused, add your Gmail under *Test users* instead).
3. **Clients → Create client → Android**: package name `com.sajeev.mail`,
   SHA-1 `65:C3:36:25:FA:4D:D7:E9:1C:BA:5D:39:8B:13:E1:CA:1E:2D:63:00` → Create.
4. In the app tap **Sign in with Google**. On "Google hasn't verified this app" tap Advanced → Go to Mail → Allow.

The SHA-1 belongs to the signing key in the `MAIL_SIGNING_*` secrets (below); builds signed with any other key get
"Google doesn't recognise this app".

**App password** (fallback, under "Use an app password instead"): turn on 2-Step Verification, make one at
<https://myaccount.google.com/apppasswords>, enable IMAP in Gmail settings. Stored encrypted (Android Keystore).

The app only talks to Google (`imap.gmail.com`, `smtp.gmail.com`, sign-in) and to a sender's unsubscribe link when you tap Unsubscribe.

## Get the APK
Every push that changes `mail/` runs the **Build Mail APK** workflow → Actions tab → latest run → `mail-apk`,
or download `Mail.apk` from the **Mail (latest build)** release (tag `mail-latest`).

## Signing (so updates install over the old version)
Add two repository secrets (Settings → Secrets and variables → Actions):
- `MAIL_SIGNING_KEYSTORE` – a keystore with key alias `mail`, base64-encoded
- `MAIL_SIGNING_PASSWORD` – its password (used for both store and key)

Make one with:
```
keytool -genkeypair -keystore mail.keystore -alias mail -keyalg RSA -keysize 2048 -validity 10000
base64 -w0 mail.keystore
```
Without them each build uses a throwaway key: Sign in with Google won't work, and you'd have to uninstall before installing a newer build.

## Build locally
```
cd mail && gradle :app:assembleRelease
```
