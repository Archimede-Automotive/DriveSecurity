# Firma permanente e prima release — 0.1.0-dev
Il candidato verificato è f5b3a15a7de56af23669ebe17d810048be563b1a, run 52098169163 SUCCESS. La pipeline signed-release.yml usa solo quel commit e ricontrolla il run (main/push/workflow/status); non ripete unit/lint già superati. Ricompila release, confronta manifest, firma, certificato SHA-256 atteso, integrità, avvio APK firmato su API33 e GitHub Release senza overwrite. Non usa Artifacts.

Configurazione GitHub Actions per **DriveSecurity** (non condividere chiavi tra applicazioni):
- repository secrets DRIVESECURITY_KEYSTORE_BASE64 (PKCS12, alias drivesecurity), DRIVESECURITY_STORE_PASSWORD, DRIVESECURITY_KEY_PASSWORD;
- repository variable DRIVESECURITY_CERT_SHA256: digest del certificato DER di firma in minuscolo, 64 caratteri senza separatori.
Il proprietario genera e conserva il keystore permanente e relativo backup cifrato offline; non pubblicare la chiave o le password né incollarle in chat, log, commit o TXT. Se già esiste una chiave permanente, usare quella e non rigenerarla. Se i secrets/variable non sono presenti, preflight non avvia build né release e segnala blocco; nessun esito di firma simulato. Una volta configurati, avviare manualmente il workflow Signed diagnostic release su main dalla scheda Actions; mai sostituire un tag esistente. Rilascio fisico e approvazione grafica esclusivamente utente.
