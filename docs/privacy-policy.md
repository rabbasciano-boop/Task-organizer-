# Informativa privacy — Task Organizer

## Dati organizzativi

Task Organizer consente di gestire attività, passaggi delle attività, note, categorie, liste e promemoria. Questi dati restano nella memoria privata del telefono in archivi cifrati separati per ogni account Google e per l'ospite, con chiavi custodite dal sistema Android. Il PIN e le impostazioni del dispositivo sono gestiti separatamente.

Il Registro ore può contenere date e orari di lavoro, pause, note e tariffa oraria. Anche queste informazioni sono conservate nell'archivio locale dell'app. Se l'utente sceglie di esportarle in CSV, viene creato un file non cifrato nella posizione selezionata: la sua protezione e l'eventuale condivisione dipendono da tale posizione e dalle scelte dell'utente.

L'app non mostra pubblicità, non vende dati e non usa strumenti di analisi del comportamento.

## Account facoltativo

L'accesso Google è facoltativo. Quando viene usato, l'app può mostrare nell'interfaccia il nome, l'indirizzo email e, se disponibile, l'immagine profilo dell'account scelto. Le attività non vengono caricate automaticamente su Firebase, Google Drive o altri servizi online.

L'accesso seleziona il profilo locale corrispondente: uscire mantenendo i dati li conserva sul telefono, senza mostrarli nel profilo ospite o in un altro account. L'accesso, da solo, non ripristina i dati su un altro telefono; per conservarli fuori dal dispositivo occorre creare un backup.

Per autenticare l’account, Google Sign-In e Firebase Authentication trattano l’identificativo dell’account, l’indirizzo email e le informazioni di profilo disponibili. Firebase Authentication può trattare anche l’indirizzo IP e le informazioni tecniche del client per la sicurezza dell’accesso. Questi servizi sono descritti nell’[informativa di Google](https://policies.google.com/privacy?hl=it) e nella [documentazione sulla privacy di Firebase](https://firebase.google.com/support/privacy#data_processing_information).

## Backup

Il backup manuale genera un file cifrato protetto dalla password scelta dall’utente. L’app non custodisce la password del backup manuale dopo l’operazione. L’utente decide dove salvare il file, ad esempio sul telefono o nel proprio spazio Google Drive. L’app non carica autonomamente il file su server propri.

Se disponibile e attivato dall’utente, il backup automatico crea una copia cifrata ogni settimana in una cartella scelta sul telefono. Per creare le copie ad app chiusa, la password viene custodita cifrata sul dispositivo con una chiave di Android Keystore separata per ogni profilo. La disattivazione rimuove la password custodita e interrompe la creazione delle copie. I file già esportati restano nella destinazione scelta. Per aprirli su un altro dispositivo serve la password originale.

Per la condivisione con Drive l'app crea una copia cifrata temporanea nella propria cache. Le copie più vecchie di sette giorni vengono eliminate all'avvio o alla preparazione di un nuovo backup; l'eliminazione dei dati locali rimuove anche queste copie. Il file salvato dall'utente su Drive o altrove resta nella destinazione scelta.

Per ricordare di creare una copia, l'app conserva sul telefono, separatamente per ogni profilo, la data dell'ultimo backup creato, il rinvio del suggerimento, la data dell'ultimo avviso e se il profilo contiene dati da salvare. Queste informazioni non vengono inviate a server e non fanno parte del file di backup.

## Notifiche e sveglie

Durante la prima configurazione l'app richiede di abilitare le notifiche per proseguire. Dopo la configurazione il permesso può essere revocato nelle impostazioni Android. Su Android 8 e versioni successive, promemoria, sveglie e suggerimenti generici sono gestiti in categorie distinte nelle impostazioni Android. La modalità sveglia può richiedere un'autorizzazione Android aggiuntiva per gli avvisi esatti.

L'app può inviare messaggi che invitano a riaprirla. Per calcolare quando inviarli, l'app conserva localmente l'ultima apertura; non serve un account e questa informazione non viene inviata a un server. Gli avvisi si possono disattivare nelle impostazioni Android.

L'app può inviare tre messaggi generici per la lista, il Registro ore e il riepilogo settimanale. Gli avvisi vengono programmati localmente e non leggono i contenuti delle attività; si possono disattivare nelle impostazioni Android.

## Conservazione ed eliminazione

L’archivio locale si conserva finché l’utente lo mantiene sul dispositivo. Le attività nel cestino e le copie locali di sicurezza soggette a scadenza vengono rimosse dopo 30 giorni ai controlli dell’app. L’utente può cancellare i dati del profilo da **Impostazioni → Account**. La cancellazione rimuove archivio, preferenze del profilo, file di recupero e chiave locale. Il PIN e le preferenze condivise di Task Organizer vengono rimossi quando si cancella l’ultimo profilo locale.

L’account Task Organizer può essere eliminato da **Impostazioni → Account → Elimina account** dopo una nuova conferma con Google. Per eliminare anche i dati sul dispositivo si può selezionare la casella nel dialogo. Firebase indica che gli IP registrati sono conservati per alcune settimane e che le altre informazioni di autenticazione sono rimosse dai sistemi attivi e di backup entro 180 giorni dall’avvio della cancellazione. Per richieste dall’esterno dell’app, consulta la pagina [Elimina l’account](account-deletion.md).

## Contatti

Se scegli di scriverci dall'app, la bozza include versione dell'app, versione di Android, modello del telefono e lingua dell'app. Non aggiunge automaticamente attività, note, dati dell'archivio o indirizzo dell'account dell'app. Quando invii l'email, il servizio di posta trasmette anche l'indirizzo del mittente e il contenuto che scegli di scrivere.

Per domande su privacy e dati personali: **taskorganizer692@gmail.com**.

Ultimo aggiornamento 10 dicembre 2026.
