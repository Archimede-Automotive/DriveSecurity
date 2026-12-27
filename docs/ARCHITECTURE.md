# Architettura e limiti — G0, 27/12/2026

## Baseline
NWD G5 Android 13/API 33, 768×1024 mdpi, RAM 4 GB, storage classe 64 GB. Task Freeform sperimentale 768×816, non viewport garantito. Samsung per prove preliminari. Firmware OEM potenzialmente modificato: non fidarsi ciecamente di proprietà o metriche esposte. Nessuna evidenza che il venditore disponga di accesso remoto; nessun risultato Android standard è prova di comportamento NWD. Primo candidato solo monitoraggio.

## Matrice di capacità (Android standard API 33)
| Controllo | App normale G1 | Device Owner G3 | Evidenza/limite |
|---|---|---|---|
| Inventario pacchetti e versioni | Sì, visibilità esplicita | Sì, limitato a utenti accessibili | PackageManager, QUERY_ALL_PACKAGES motivato da funzione sicurezza; nessuna enumerazione globale cross-user garantita |
| Installazioni/aggiornamenti/rimozioni | Eventi osservabili + confronto snapshot | Idem, logging quando disponibile | Broadcast dinamici mentre processo attivo; riconciliazione all'avvio/ripresa, non log completo né blocco preventivo |
| Identità APK | Firma corrente/storia e hash APK selezionato | Idem + installazione mediata dove consentita | GET_SIGNING_CERTIFICATES, SigningInfo; pin SHA-256 certificati distinti da SHA-256 file, multi-signer set completo, rotazione esplicitamente autorizzata; archivio non equivale a verifica crittografica completa di tutti gli split |
| Provenienza installazione | getInstallSourceInfo parziale | Non necessariamente completa | Origine può essere nulla o non visibile, non dimostra l'identità di un attore remoto |
| PIN | Protegge solo funzioni dell'app | Protegge comandi DPC dell'app | Localmente, nessun PIN universale del package installer |
| Bloccare nuove installazioni | No | DISALLOW_INSTALL_APPS da verificare anche ADB, store, aggiornamenti | Non promettere blocco del firmware, processi root o installatori OEM; non intercetta ogni richiesta con dialogo PIN |
| Origini sconosciute | Stato proprio canRequestPackageInstalls; guida manuale, nessun set globale | DISALLOW_INSTALL_UNKNOWN_SOURCES_GLOBALLY | Non copre ADB e store attendibili; stato altrui non inferito |
| Debug USB/Wi-Fi | Lettura impostazioni se accessibile; UNKNOWN altrimenti | DISALLOW_DEBUGGING_FEATURES dopo prova recupero | Flag non prova sessione attiva; vecchie porte TCP/OEM da auditare via ADB autorizzato in sola lettura |
| Installatori privilegiati | Indizi: flag sistema e permessi richiesti/concessi visibili | DPC non è root o modifica firmware | Verifica esterna dump package/allowlist privapp, UID condivisi; niente disabilitazione automatica |
| OTA/servizi remoti | Inventario e indicatori, non attribuzione | Eventuale policy update Android, non necessariamente OTA OEM | Analisi statica separata di APK originali e snapshot rete, non scansione offensiva |
| Rete | API stato connettività, niente log connessioni di altre app | Network logging DPM (DNS/connect, batch, limiti utenti/coverage) | VPN locale solo opt-in futuro con valutazione compatibilità, niente MITM o raccolta payload; nessun rilevamento esaustivo |
| Rapporti | Export manuale SAF, dati minimizzati | Idem | Timestamp, copertura, redazione, nessun upload/telemetria |

Device Owner non equivale a Device Admin legacy o Profile Owner. Provisioning standard su dispositivo non ancora gestito: per test ADB richiede condizioni (nessun account/utente secondario/profilo) e supporto OEM; provisioning produzione solitamente richiede reset. Non rimuovere account, non tentare enrollment sul NWD/Samsung personale e non resettare senza autorizzazione. Prima usare emulatore o dispositivo dedicato e prova di deprovisioning. Per i servizi privilegiati occorrono evidenze a livello sistema: una normale app e un DPC non possono garantire controllo su firmware, MCU o root.

## Moduli proposti (Kotlin Android, JDK 17, minSdk 26 proposto, compile/target 33 o superiore verificato)
- :app UI adaptive e navigation, Android WindowInsets/runtime size; nessun controllo globale delle barre.
- :domain Capability (SUPPORTED/UNSUPPORTED/UNKNOWN/ERROR), Observation(source, time, coverage, confidence), TrustRecord(package, signer set, version, approval), Event, GuardState; niente finti valori positivi. Nessun punteggio opaco.
- :inventory wrapper PackageManager, snapshot differenziale, signer e source reader, classificazione indizi; scanner bounded e in background a richiesta.
- :storage archivio privato Room (schema/migrazioni/test), log bounded, baseline approvata esplicitamente, Android Keystore per chiavi; no backup cloud dati sensibili. Identità e rapporti solo locali.
- :auth futura derivazione PIN con salt casuale e KDF robusta testata, confronto costante, rate limit/backoff persistente, sessione breve, nessun PIN hardcoded, niente registrazione nei log. Recupero proprietario documentato prima di enrollment. No sblocco remoto.
- :policy interfaccia separata: MonitorOnly (default, nessuna mutazione) e DpcAdapter in fase successiva isolata; test fail-closed, verifica ownership e readback ogni transizione. G1 nessun DeviceAdminReceiver o permessi di installazione, nessuna accessibilità abusiva.
- :report export esplicito ACTION_CREATE_DOCUMENT, JSON/TXT locale, redazione IP/identificativi e opzionale dettaglio, nessuna credenziale, validazione size/schema.
- :integration futuro DriveHome/DriveHub tramite IPC autenticato UID+certificato, niente broadcast sensibili; stato read-only di copertura, nessun comando admin remoto.

## Modello manutenzione futuro (design non attivo)
ANALISI -> (gate e consenso) PROTETTO -> (PIN + richiesta autorizzazione) MANUTENZIONE -> PROTETTO. ERROR/UNKNOWN esplicito se policy non verificabili; mai mostrare protetto per una chiamata riuscita senza readback. Durata breve configurabile (proposta 5 min), timer monotono, persistenza stato, chiusura anticipata; ripristino restrizioni proprie al timeout, boot, resume; schedulazione e power/sleep testate: nessuna garanzia di scadenza esatta se OS sospende/arresta il processo. Crash/riavvio: sessione invalidata, tentativo ripristino con stato verificabile. Nessuna autorizzazione permanente implicita. La finestra aperta non garantisce esclusività per singolo APK: un installer concorrente può agire. Preferire mediazione del proprio installer verificato se fattibile, senza promettere approvazione universale. Rischio esplicito e test su OEM.
Preservare policy di terzi e registrare solo quelle impostate dall'app. Non bloccare disinstallazione, debug, USB, rete, recovery o OTA indiscriminatamente. Prima del G3 verificare rollback locale, accesso fisico, backup, recupero PIN, assenza dipendenze critiche e percorso di rimozione ownership. Se fallisce, restare in analisi. Test solo a veicolo fermo.

## Fonti Android ufficiali
- https://developer.android.com/reference/android/os/UserManager
- https://developer.android.com/reference/android/app/admin/DevicePolicyManager
- https://developer.android.com/work/guide
- https://developer.android.com/work/dpc/dedicated-devices
- https://developer.android.com/reference/android/content/pm/PackageManager
- https://developer.android.com/training/package-visibility/declaring
- https://developer.android.com/work/dpc/logging.html
- https://developer.android.com/tools/adb
