# Informativa privacy — Task Organizer

> Bozza da verificare e pubblicare su un sito web prima della distribuzione su Google Play.

## Dati organizzativi

Task Organizer consente di gestire attività, passaggi delle attività, note, categorie, liste e promemoria. Questi dati restano nella memoria privata del telefono in archivi cifrati separati per ogni account Google e per l'ospite, con chiavi custodite dal sistema Android. Il PIN e le impostazioni del dispositivo sono gestiti separatamente.

Il Registro ore può contenere date e orari di lavoro, pause, note e tariffa oraria. Anche queste informazioni sono conservate nell'archivio locale dell'app. Se l'utente sceglie di esportarle in CSV, viene creato un file non cifrato nella posizione selezionata: la sua protezione e l'eventuale condivisione dipendono da tale posizione e dalle scelte dell'utente.

L'app non mostra pubblicità, non vende dati e non usa strumenti di analisi del comportamento.

## Account facoltativo

L'accesso Google è facoltativo. Quando viene usato, l'app può mostrare nell'interfaccia il nome, l'indirizzo email e, se disponibile, l'immagine profilo dell'account scelto. Le attività non vengono caricate automaticamente su Firebase, Google Drive o altri servizi online.

L'accesso seleziona il profilo locale corrispondente: uscire mantenendo i dati li conserva sul telefono, senza mostrarli nel profilo ospite o in un altro account. L'accesso, da solo, non ripristina i dati su un altro telefono; per conservarli fuori dal dispositivo occorre creare un backup.

Il servizio di autenticazione è fornito da Google Firebase Authentication e Google Sign-In, soggetti alle rispettive informative.

## Backup

Il backup manuale genera un file cifrato protetto dalla password scelta dall'utente. La password non viene conservata dall'app e non può essere recuperata. L'utente decide dove salvare il file, ad esempio sul proprio spazio Drive, OneDrive o su un supporto esterno. L'app non carica autonomamente il file su server propri.

Per la condivisione con Drive l'app crea una copia cifrata temporanea nella propria cache. Le copie più vecchie di sette giorni vengono eliminate all'avvio o alla preparazione di un nuovo backup; l'eliminazione dei dati locali rimuove anche queste copie. Il file salvato dall'utente su Drive o altrove resta nella destinazione scelta.

Per ricordare di creare una copia, l'app conserva sul telefono, separatamente per ogni profilo, la data dell'ultimo backup creato, il rinvio del suggerimento, la data dell'ultimo avviso e se il profilo contiene dati da salvare. Queste informazioni non vengono inviate a server e non fanno parte del file di backup.

## Notifiche e sveglie

Durante la prima configurazione l'app richiede di abilitare le notifiche per proseguire. Dopo la configurazione il permesso può essere revocato nelle impostazioni Android. Su Android 8 e versioni successive, promemoria, sveglie e suggerimenti generici sono gestiti in categorie distinte nelle impostazioni Android. La modalità sveglia può richiedere un'autorizzazione Android aggiuntiva per gli avvisi esatti.

L'app può inviare messaggi che invitano a riaprirla. Per calcolare quando inviarli, l'app conserva localmente l'ultima apertura; non serve un account e questa informazione non viene inviata a un server. Gli avvisi si possono disattivare nelle impostazioni Android.

L'app può inviare tre messaggi generici per la lista, il Registro ore e il riepilogo settimanale. Gli avvisi vengono programmati localmente e non leggono i contenuti delle attività; si possono disattivare nelle impostazioni Android.

## Conservazione ed eliminazione

L'utente può cancellare i dati locali dalle opzioni dell'app. L'operazione elimina archivio cifrato, preferenze, widget, file di recupero e chiave di cifratura locale.

L'utente che ha creato un account può eliminarlo dalla sezione Account dell'app, dopo nuova conferma con il fornitore usato per l'accesso. Per richieste di assistenza o eliminazione, contattare **taskorganizer692@gmail.com**.

## Contatti

Se scegli di scriverci dall'app, la bozza include versione dell'app, versione di Android, modello del telefono e lingua dell'app. Non aggiunge automaticamente attività, note, dati dell'archivio o indirizzo dell'account dell'app. Quando invii l'email, il servizio di posta trasmette anche l'indirizzo del mittente e il contenuto che scegli di scrivere.

Per domande su privacy e dati personali: **taskorganizer692@gmail.com**.

Ultimo aggiornamento della bozza: 28 novembre 2026.
