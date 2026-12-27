# Listing Play Store — TG Decrypt (IT)

## Title (30 char max)
TG Decrypt

## Short description (80 char max)
Salva le foto a autodistruzione di Telegram prima che le bruci.

## Full description (4000 char max)
TG Decrypt salva le foto che Telegram brucia.

Mandi una foto con il timer? La imposti «vista una volta»? Telegram la
conserva nella cache come file cifrato (.enc) con una chiave separata
(.enc.key) — e alla scadenza la cancella per sempre. TG Decrypt fa una
sola cosa, ma la fa bene: unisce le coppie, decripta in AES-256-CTR e
lascia una copia in chiaro nella tua galleria, a risoluzione originale.

FUNZIONI
• Scan della cache di Telegram (esterna + interna, path multipli)
• Decriptazione AES-256-CTR con la chiave per ogni file
• Copia in Pictures/Telegram Decrypted: foto, video e voice a risoluzione originale
• «Decripta solo i nuovi» + job giornaliero automatico: nulla da rifare, nessun duplicato
• Stato per ogni file: pronta / senza chiave / decriptata / già fatta
• Android 10→16, WSA e telefono rootato

ROOT?
Con root (Magisk / KernelSU / Shizuku) l'app legge anche la cache interna
dove Telegram tiene le chiavi: funzione completa. Senza root: lista e
anteprima dei media, decriptazione dove i permessi lo consentono.

PRIVACY
Zero permission. Zero rete. Zero dati raccolti o condivisi: tutto resta sul
telefono. Nessun account, nessun annuncio.

PERFETTA PER
• Backup privati delle foto mandate con timer o «vista una volta»
• Recuperare i media effimere prima che scadano
• Archiviare le memorie effimere di Telegram in galleria o cloud personale

TG Decrypt è un tool locale in Kotlin con Material 3: veloce, senza rete,
senza sorprese. Il contratto con Telegram è semplice e la nostra parte è
piccola: se un giorno cambiasse cache, noi ci adattiamo.

Installala, manda una foto effimera, premi «Scansiona»: le foto che Telegram
brucia, tu le tieni.

## Category
Tools (primary) · Photos & Video (secondary)

## Keywords (ASO)
telegram foto autodistruzione, timer foto, view once, salvare foto telegram,
cache telegram, foto effimere, decrypt, backup foto telegram, media saver,
telegram photos saver, ephemeral photos

## Screenshot captions
1. Scan: trova .enc + chiavi nella cache di Telegram
2. Lista con stato: pronta / senza chiave / decriptata
3. Decripta solo i nuovi (o tutto) in un tap
4. Le foto in chiaro in Pictures/Telegram Decrypted
5. Android 15/16, WSA e telefono rootato

## Feature graphic (1024x500)
Sfondo #1E96F2 + lucchetto/aereo a sinistra + tagline:
«Le foto che Telegram brucia, tu le tieni.»

## What's new (v1.0)
Prima release: scan cache, decriptazione AES-256-CTR, copia in galleria,
job giornaliero «solo i nuovi», diagnostica via/chiavi, modulo LSPosed
per il blocco screenshot.
