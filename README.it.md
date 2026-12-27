# TG Decrypt

**TG Decrypt conserva i media effimeri di Telegram.**

Le foto inviate con il timer o impostate «vista una volta» vengono conservate
nella cache di Telegram come file cifrati (`.enc`) insieme a una chiave
separata (`.enc.key`) — e alla scadenza Telegram li elimina definitivamente.
TG Decrypt li recupera finché esistono: unisce ogni file alla sua chiave,
decripta in AES-256-CTR e salva una copia in chiaro nella galleria, a
risoluzione originale.

## Cosa fa

1. Scansiona la cache di Telegram:
   - `.enc` (file cifrati) in `/storage/emulated/0/Android/data/org.telegram.messenger/cache/`
   - `.enc.key` (48 byte: key AES 32 + IV 16) in `/data/data/org.telegram.messenger/cache/`
2. Decripta ogni coppia con **AES-256-CTR** (key = primi 32 byte del `.enc.key`;
   IV = byte 32..43 + `00000000`, come fa Telegram: gli ultimi 4 byte dell'IV
   sono il contatore del blocco).
3. Salva una copia in chiaro in **`Pictures/Telegram Decrypted`** (visibile in galleria).
4. Ricorda quali file ha gia decriptato: «Decripta solo i nuovi» + job
   giornaliero automatico (WorkManager).
5. Tap su una riga = decripta solo quel file.

## Bonus: blocco screenshot

L'app dichiara anche `META-INF/xposed/java_init.list` + `scope.list` → e un
**modulo LSPosed** (API moderna `io.github.libxposed`, scope automatico:
`org.telegram.messenger`): se LSPosed e installato e il modulo e attivo,
il `FLAG_SECURE` viene azzerato in `WindowManagerGlobal.addView` e gli screenshot
nelle chat protette (segrete, «no screenshots», media a scomparsa) funzionano.
Senza LSPosed l'app resta valida per la decriptazione; in alternativa usate un
modulo framework che disattiva FLAG_SECURE o patchate Telegram con apktool.

## Requisiti

- Telefono Android **rootato** (Magisk / KernelSU / APatch): serve `su -c`.
- Telegram for Android installato (non Telegram X / Web).

## Build

```bash
cd tg-decryptor
export JAVA_HOME=$(/usr/libexec/java_home -v 21)   # o qualsiasi JDK 17-21
./gradlew :app:assembleDebug
# APK: app/build/outputs/apk/debug/app-debug.apk
```

Min SDK 29, target/compile SDK 35 (Android 15). Dipendenze: appcompat,
recyclerview, work-runtime, coroutines; `io.github.libxposed:api:102.0.0` solo
in compileOnly (per il hook LSPosed).

## Note forensi

- `deleteFiles()` di Telegram cancella `.enc` e `.enc.key` **insieme**: se manca
  uno dei due, la foto e persa (con FBE + TRIM il recupero post-cancellazione e
  quasi sempre impossibile).
- Le foto delle chat segrete *senza* timer non passano da questo percorso:
  sono cifrate con la chiave della chat (DB `cache4.db`, tabella `enc_chats`),
  fuori dallo scope di questa app.