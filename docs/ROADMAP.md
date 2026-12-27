# Roadmap e criteri di uscita

| Gate | Obiettivo | Condizione |
|---|---|---|
| G0 | Inizializzazione documentale, architettura, fattibilità, design | Repository verificata, sincronizzazione checkpoint, proposta grafica non approvata |
| G1 | 0.1.0-dev Monitor | Kotlin/Gradle toolchain, inventory/signers/events/diff/report, dashboard adattiva, zero mutazioni o rete; CI unit+lint+assemble, manifest/permessi, firma e integrità; APK solo Release |
| G2 | Collaudo Samsung e NWD in sola lettura | Confrontare inventario con ADB autorizzato, pacchetto di test installato/aggiornato/rimosso, visibilità, falso positivo, sospensione/riavvio, layout, baseline; utente approva grafica |
| G3 | Laboratorio amministrativo isolato | Validare Device Owner su dispositivo di prova, limitazioni ADB/store/OEM, timer e crash/boot, rollback e recupero; nessuna attivazione NWD |
| G4 | Hardening NWD esclusivamente autorizzato | Dopo gli altri APK collaudati; inventario installatori e servizi, piano ripristino e verifica OEM, applicare una policy per volta con readback, test CAN/MCU/HVAC/audio/volante/GPS/retrocamera/proiezione/ACC |
| G5 | Integrazione e manutenzione | IPC read-only autenticato verso DriveHome, report locale, aggiornamenti firmati, regressione e riesame periodico |

Test negativi: firma errata e rotazione non approvata, package/installer invisibile, eventi persi e pacchetti rimossi, stato non supportato/errore, PIN retry e timeout, manutenzione concorrente, riavvio/process death/clock rollback, policy già di terzi, fallimento readback/rollback, DB corrotto, export annullato e redatto. Test layout fullscreen e freeform con insets, font scale, IME, resize, giorno/notte, touch >=48dp. Mai interpretare CI verde come prova fisica. Prima della release: toolchain pinned, dipendenze minime, workflow permessi minimi, firma continuativa gestita con secrets esistenti solo dopo verifica, APK hash e signer verificati. Non usare Artifacts per consegna.

Prossimo: approvazione proposta e implementazione G1, con build/test reali e verifica manuale utente. Nessun test eseguito in G0.
