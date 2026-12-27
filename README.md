# TG Decrypt

<p align="center">
  <img src="logo/logo-tg-decrypt-512.png" width="128" alt="TG Decrypt logo">
</p>

<h1 align="center">TG Decrypt</h1>

<p align="center"><em>Preserving Telegram's ephemeral media — on-device, at original resolution.</em></p>

<p align="center">
  <img src="https://img.shields.io/badge/API-29%2B-3DDC84?logo=android&logoColor=white" alt="minSdk 29">
  <img src="https://img.shields.io/badge/target%20SDK-36%20(Android%2016)-3DDC84?logo=android&logoColor=white" alt="target SDK 36">
  <img src="https://img.shields.io/badge/Kotlin-2.0-7F52FF?logo=kotlin&logoColor=white" alt="Kotlin 2.0">
  <img src="https://img.shields.io/badge/permissions-0-brightgreen" alt="zero permissions">
  <img src="https://img.shields.io/badge/network-0-brightgreen" alt="zero network">
  <img src="https://img.shields.io/badge/LSPosed-module-1E96F2" alt="LSPosed module">
  <img src="https://img.shields.io/badge/license-MIT-yellow" alt="MIT license">
</p>

**TG Decrypt preserves Telegram's ephemeral media.**

Photos sent with a timer or marked «view once» are stored in Telegram's cache
as encrypted files (`.enc`) alongside a separate key file (`.enc.key`) — and
when they expire, Telegram deletes both permanently. TG Decrypt recovers them
while they still exist: it pairs each file with its key, decrypts it with
AES-256-CTR and stores a clear copy in your gallery, at original resolution.

## Features

- Cache scanning across external and internal paths, with multi-namespace
  fallbacks (WSA, emulators, odd mount layouts)
- AES-256-CTR decryption with a per-file key (`.enc.key`: 32-byte key +
  16-byte IV)
- Exports photos, videos and voice notes to `Pictures/Telegram Decrypted`
  via MediaStore, at original resolution
- Incremental mode («new only») plus a daily scheduled job: no rework, no
  duplicates
- Per-file status reporting: ready / missing key / decrypted / processed,
  with single-tap decryption per row
- Android 10–16, Windows Subsystem for Android and rooted devices

## How it works

1. **Scans Telegram's cache** for `.enc` files (encrypted media) and their
   `.enc.key` (48 bytes: 32-byte AES key + 16-byte IV).
2. **Decrypts each pair with AES-256-CTR** — key = first 32 bytes of the key
   file; IV = bytes 32–43 + `00000000` (the last 4 IV bytes are the block
   counter, exactly as Telegram itself does).
3. **Writes clear copies to `Pictures/Telegram Decrypted`** via MediaStore —
   visible in your gallery, at original resolution.
4. **Remembers what it already decrypted**: «decrypt new only» skips done
   files. No duplicates, nothing to redo.

## Screenshots

<table>
  <tr>
    <td width="33%" align="center">
      <img src="screenshots/ui-3-lista.png" alt="Scan results with per-file status"><br>
      <sub>Scan: per-file status — ready / no key</sub>
    </td>
    <td width="33%" align="center">
      <img src="screenshots/ui-4-decripta.png" alt="Decryption with progress"><br>
      <sub>«Decrypt all» with progress</sub>
    </td>
    <td width="33%" align="center">
      <img src="screenshots/ui-15-api36-decripta.png" alt="Main screen on Android 16"><br>
      <sub>Main screen on Android 16</sub>
    </td>
  </tr>
  <tr>
    <td width="33%" align="center">
      <img src="screenshots/ui-8-wsa-lista.png" alt="Running under Windows Subsystem for Android"><br>
      <sub>Windows Subsystem for Android</sub>
    </td>
    <td width="33%" align="center">
      <img src="screenshots/ui-19-launcher-logo.png" alt="Launcher icon next to Telegram"><br>
      <sub>Next to Telegram in the launcher</sub>
    </td>
  </tr>
</table>

## Why it exists

Telegram keeps ephemeral media in its cache as an encrypted file plus a
separate key file, and on expiry `deleteFiles()` removes `.enc` and
`.enc.key` **together**: if either one is missing, the photo is lost (with
FBE + TRIM, recovery after deletion is almost always impossible). So the only
window to save a photo is while the pair still exists — which is exactly what
this app does.

## Root & compatibility

| Environment | Behavior |
|---|---|
| **Rooted** (Magisk / KernelSU / APatch) | Full function: also reads the internal cache where Telegram keeps the keys (`su -c`, auto-detects the right su flavor) |
| **No root** | Media list and preview; decryption wherever permissions allow (direct file API) |
| **Emulators / `adb root`** | A FIFO root bridge works even where `no_new_privs` kills setuid |
| **WSA & odd mount namespaces** | Tries `/data/data`, `/data/user/0` and `/data/user_de/0` |
| **Android 10 → 16** | minSdk 29, target/compile SDK 36 |

## Bonus: LSPosed module (screenshot block)

The APK also ships `META-INF/xposed/java_init.list` + `scope.list`, so it
doubles as an **LSPosed module** (modern `io.github.libxposed` API, scope:
`org.telegram.messenger`). With LSPosed installed and the module active,
`FLAG_SECURE` is cleared in `WindowManagerGlobal.addView` and screenshots work
in protected chats (secret chats, «no screenshots», disappearing media).
Without LSPosed the app remains valid for decryption; alternatives: a
framework module that disables FLAG_SECURE, or patching Telegram with apktool.

## Privacy

**Zero permissions. Zero network. Zero data collected or shared:** the
manifest declares no `<uses-permission>` at all — not even `INTERNET`. No
account, no ads, no analytics. Everything stays on your phone.

## Use cases

- Private archives of timer and «view once» media
- Recovery of ephemeral media before expiry
- Long-term archiving of Telegram media to the gallery or a personal cloud

TG Decrypt is a fully local Kotlin application built on Material 3: no network
access, no accounts, no analytics. Its integration surface with Telegram is
deliberately small — if Telegram's cache layout ever changes, the app adapts.

## Build

```bash
export JAVA_HOME=$(/usr/libexec/java_home -v 21)   # or any JDK 17–21
./gradlew :app:assembleDebug
# APK: app/build/outputs/apk/debug/app-debug.apk
```

Stack: AGP 8.7.3 · Kotlin 2.0.21 · Material 3 · RecyclerView · WorkManager ·
coroutines. `io.github.libxposed:api` is `compileOnly` (hook only).

## Project layout

```
app/src/main/java/com/tgdecrypt/
├── MainActivity.kt        # UI: scan / decrypt new / decrypt all, status list
├── TgDecryptor.kt         # cache scan, AES-256-CTR decryption, MediaStore output
├── RootShell.kt           # su probing, FIFO root bridge, direct-file fallback
├── AutoDecryptWorker.kt   # daily WorkManager job («new only»)
└── SecureHook.kt          # LSPosed hook: clears FLAG_SECURE
```

## Limits

- Secret-chat photos *without* a timer don't go through this path: they are
  encrypted with the chat key (DB `cache4.db`, table `enc_chats`) — out of
  scope.
- If either `.enc` or `.enc.key` is missing, the photo cannot be recovered.

## License

MIT — see [LICENSE](LICENSE).

---

🇮🇹 Italian version: [README.it.md](README.it.md) · Store listings:
[store/](store/)