# GitHub publishing kit — TG Decrypt

Everything to paste when creating / publishing the repo on GitHub.

## Repo

- **Name:** `tg-decrypt` (matches the app name; `tg-decryptor` works too)
- **Visibility:** Public
- **Website:** Play Store URL (fill in once published)
- **Social preview (1280×640):** a 2× export of `logo/logo-tg-decrypt-512.png`
  (or `logo/proposta-2-chiavaiola-foto-512.png` upscaled)
- **Releases:** tag `v1.0` and attach the APK

## About (description field, ≤ 350 chars)

> Android utility that preserves Telegram's ephemeral media: pairs cached
> `.enc` files with their per-file keys, decrypts with AES-256-CTR and
> exports clear copies to the gallery at original resolution. Root optional
> · zero permissions · no network · LSPosed module re-enables screenshots in
> protected chats.

(~330 chars — GitHub enforces 350 on the description field)

### Versione italiana (se preferisci l'IT nel campo About)

> Utilità Android che conserva i media effimeri di Telegram: unisce i file
> `.enc` cifrati della cache alle chiavi per-file, decripta in AES-256-CTR ed
> esporta copie in chiaro in galleria a risoluzione originale. Root
> opzionale · zero permission · nessuna rete · include un modulo LSPosed per
> gli screenshot nelle chat protette.

(~310 chars)

### Alternatives

**Punchier (234 chars):**

> Save the photos Telegram burns. Scans Telegram's cache for encrypted media,
> decrypts with AES-256-CTR and drops clear copies in your gallery. Root
> optional, zero permissions, fully offline — plus an LSPosed module for
> screenshots in protected chats.

**Technical (262 chars):**

> Rescues Telegram's ephemeral media (timer / view-once): scans the app cache
> for `.enc` + `.enc.key` pairs, decrypts with AES-256-CTR and exports to
> `Pictures/Telegram Decrypted` at original resolution. Works rooted, on WSA
> and emulators; ships an LSPosed module that removes FLAG_SECURE.

## Topics (paste all — 20 max)

```
android kotlin telegram android-app material-3 lsposed lsposed-module root
aes-256 decrypt ephemeral-photos self-destructing-photos view-once
photo-saver telegram-cache media-saver workmanager offline-first
privacy-first android-16
```

## Checklist

- [x] English `README.md` (badges, screenshots, features, build)
- [x] `README.it.md` (Italian version, linked from the README)
- [x] `LICENSE` (MIT) + `.gitignore`
- [x] `git init`, initial commit, push (`2b3706f` on `main`)
- [x] Repo created: https://github.com/kimcerra8831337/tg-decrypt — About + 20 topics
- [x] Release `v1.0` with `TG-Decrypt-final.apk` (asset + SHA-256)
- [ ] Upload the social preview (1280×640)
- [ ] Once on the Play Store: add the store URL in the About «Website» field