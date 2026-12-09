# Mail Groups (Gmail only)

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
Google needs an **app password** for this (your normal password won't work):
1. Turn on 2-Step Verification for your Google account.
2. Open <https://myaccount.google.com/apppasswords>, create one named "Mail Groups", copy the 16 letters.
3. Gmail → Settings → See all settings → Forwarding and POP/IMAP → **Enable IMAP**.

The password is stored encrypted on the phone (Android Keystore). The app only talks to `imap.gmail.com` / `smtp.gmail.com`
(and to a sender's unsubscribe link when you tap Unsubscribe).

## Get the APK
Every push that changes `mail/` runs the **Build Mail Groups APK** workflow → Actions tab → latest run → `mailgroups-apk`,
or download `MailGroups.apk` from the **Mail Groups (latest build)** release (tag `mail-latest`).

## Signing (so updates install over the old version)
Add two repository secrets (Settings → Secrets and variables → Actions):
- `MAIL_SIGNING_KEYSTORE` – a keystore with key alias `mail`, base64-encoded
- `MAIL_SIGNING_PASSWORD` – its password (used for both store and key)

Make one with:
```
keytool -genkeypair -keystore mail.keystore -alias mail -keyalg RSA -keysize 2048 -validity 10000
base64 -w0 mail.keystore
```
Without them each build uses a throwaway key, so you'd have to uninstall before installing a newer build.

## Build locally
```
cd mail && gradle :app:assembleRelease
```
