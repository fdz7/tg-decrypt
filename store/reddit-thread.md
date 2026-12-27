# Reddit thread — TG Decrypt

## Title (choose one, ≤300 chars)

1. **Telegram deletes your timer and «view once» photos forever. I built an open-source app that keeps them**
2. **TG Decrypt — open-source Android app that decrypts Telegram's ephemeral photos (AES-256-CTR, zero permissions)**
3. **I built a tiny Android app that saves Telegram's self-destructing photos before they vanish (open source, no permissions)**

## Body (EN)

Hey folks — I've been working on **TG Decrypt**, a small open-source Android
app that rescues Telegram's ephemeral media: photos and videos sent with a
timer or set to «view once».

**The problem:** Telegram keeps these files in its cache encrypted (`.enc`
plus a separate `.enc.key`), and when they expire it deletes both. Once
they're gone, they're gone for good — with file-based encryption and TRIM,
recovery after deletion is basically impossible.

**What the app does:**

- Scans Telegram's cache (external + internal, multiple paths — works on WSA
  and emulators too)
- Decrypts each pair with AES-256-CTR using the per-file key
- Saves clear copies to `Pictures/Telegram Decrypted` — photos, videos and
  voice notes, at original resolution
- «New only» mode + a daily job: no duplicates, nothing to redo
- Per-file status (ready / missing key / decrypted) and tap-to-decrypt a
  single file

**Bonus:** the APK doubles as an LSPosed module — with LSPosed active it
clears `FLAG_SECURE`, so screenshots work in protected and secret chats too.

**The boring part I'm proud of:** zero permissions, zero network, zero
analytics. No account, no ads. Kotlin + Material 3, minSdk 29 → target 36.
Rooted phones get full function (it reads the internal cache where Telegram
keeps the keys); unrooted devices get the media list, previews and
decryption wherever permissions allow.

Open source (MIT): https://github.com/fdz7/tg-decrypt
APK: https://github.com/fdz7/tg-decrypt/releases/tag/v1.0

Feedback welcome — especially if your Telegram cache layout differs (I try
several paths already). And if the screenshot-block bonus misbehaves on your
setup, tell me!

## Posting notes

- **Subreddits (in order):** r/androidapps (flair: Open Source), r/Telegram,
  r/SideProject · bonus: r/privacy (zero-permissions angle), r/android
- **Attach 2–3 images:** `screenshots/ui-3-lista.png` (status list),
  `screenshots/ui-15-api36-decripta.png` (main screen),
  `screenshots/ui-19-launcher-logo.png` (launcher icon)
- **First comment:** put the APK release link + a one-line «how it works»
  (some subreddits prefer links in comments)
- **Tone:** reply to every comment in the first 24h — Reddit rewards it
- Italian version available on request (store/listing-it.md style)