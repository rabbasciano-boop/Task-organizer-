# Revisione generale — verifiche del 3 dicembre 2026

## Archivio cifrato, Android 7 e PIN

Su Honor 6X, Android 7, un test isolato con il codice originale ha riprodotto AEADBadTagException nel rileggere 500 attività sintetiche. La cifratura ora elabora lo stesso messaggio AES-GCM in porzioni, senza modificare il formato; non restituisce i dati prima del controllo del tag. Test JVM confrontano cifratura precedente e nuova in entrambe le direzioni, anche oltre 512 KB, e rifiutano dati alterati. Test Android in un'app separata hanno verificato 500, 1.000 e 2.000 attività, archivio precedente piccolo, manomissione e backup/password errata.

È emerso inoltre che Android 7 non offre `PBKDF2WithHmacSHA256` nel provider di sistema: coinvolgeva backup e PIN. Il fallback usa l'implementazione PBKDF2-HMAC-SHA256 di Bouncy Castle, stesso numero di iterazioni, sale e codifica UTF-8. Test con vettori indipendenti e password accentate, backup e PIN sono passati su Honor e Motorola, sempre con archivi temporanei. Non è stato provato il recupero di archivi già corrotti: non sovrascriverli o considerarli recuperabili.

La copia ottimizzata dell'Honor è stata avviata e ha riletto 1.000 attività, cercato un elemento, creato e verificato un PIN di prova dopo riapertura. Il runner dei test debug non è compatibile con le classi ottimizzate della release: i test automatici Android riportati sopra si riferiscono alla copia debug; non indicano un crash dell'app normale.

## Ricerca

Indicizzazione e ordinamento su thread di lavoro; testo normalizzato riutilizzato; ricerca annullabile con attesa di 200 ms dopo l'ultima modifica. Durante il caricamento non vengono mostrati risultati superati o un falso messaggio di lista vuota. I test su Honor coprono filtri, modifica dell'attività, ripristino dello stato e ricerca per parole e accenti.

Misurazioni esplorative su Honor, una ricerca per carico, calcolo dei soli risultati con indice già costruito: 500 attività 24,4 ms; 1.000 23,1 ms; 2.000 25,5 ms. Il precedente test registrava circa 68–86, 160–171 e 320–406 ms rispettivamente sul thread principale. Le misurazioni non comprendono l'indicizzazione iniziale, la pausa di 200 ms né il tempo fino al disegno; non sono un benchmark completo della fluidità.

## Drive, lingue e interfaccia

Le copie cifrate temporanee di Drive hanno nome con data e ora. Le copie più vecchie di sette giorni sono rimosse all'avvio o prima di prepararne una nuova; eliminando i dati locali vengono rimosse anche le copie temporanee. I file già salvati dall'utente non sono rimossi. Le due bozze della privacy policy descrivono questo comportamento. Il bundle è stato compilato e `BundleConfig.pb` conferma `LANGUAGE` con `negate: true` (divisione per lingua disattivata); l'APK contiene le risorse inglesi oltre a quelle predefinite italiane.

La barra usa la dimensione di testo configurata, riducendola solo se necessario per mantenere l'etichetta selezionata su una riga. La prova automatica sull'Honor verifica la presenza della voce, ma non sostituisce un controllo visivo con testo grande e TalkBack.

L'inserimento rapido non ignora più un'indicazione relativa a causa di una data con mese non valida, e non trasforma la data non valida in un giorno diverso. Il campo rapido della Home usa un ordine condiviso con la lista invece di un indice fisso.

La guida italiana e inglese descrive la codifica CSV e la possibile scelta del separatore. Il runner dei test ripristina la lingua precedente dell'app al termine su Android 13 e successivi. La verifica della Home e del nome del backup Drive è passata sull'Honor nella copia debug. La guida aggiornata è stata installata sul Motorola dopo il termine delle prove di promemoria.

Il messaggio già presente avvisa se un backup non è stato verificato e può essere incompleto. Non viene cancellato automaticamente il documento scelto: il provider potrebbe aver restituito un file preesistente. L'accesso a modifica dalla card della Home resta intenzionalmente a due tocchi, come da scelta della proprietaria. Il progetto contiene `distributionSha256Sum` e il workflow di validazione del wrapper su GitHub è passato per il commit `5ee3d4b`; il checksum della distribuzione non è stato confrontato con la fonte ufficiale, non disponibile durante la verifica.

## Da completare

La versione ottimizzata è stata installata sul Motorola senza disinstallare l'app. L'utente conferma che le attività sono presenti, ricerca e barra funzionano, il nuovo backup è su Drive, il ripristino ha funzionato, i widget si aggiornano, sveglia e azioni «Posticipa» e «Completa» funzionano e uscita/rientro con Google funziona. L'utente ha confermato che la Home sul tablet in verticale si vede bene.

La rotazione della schermata Backup faceva perdere il file selezionato. Ora viene conservato soltanto il riferimento al documento e il file cifrato viene riletto; la password non viene salvata e va reinserita. Test automatico con ricreazione della schermata passato sull'Honor; l'utente conferma sul Motorola che il file resta selezionato ruotando. Se il documento non è più accessibile viene mostrato un errore, senza modificare i dati.

L'utente conferma che la Home con tastiera aperta funziona in orizzontale, che la schermata provata è leggibile con i caratteri al massimo anche in orizzontale e che i temi sono leggibili. Una data non valida viene rifiutata con un messaggio di errore. Per l'Honor l'utente considera sufficienti le verifiche già eseguite, senza ulteriori misurazioni dei tempi di apertura e salvataggio. La pubblicazione resta da preparare. Nessuna prova sintetica garantisce la lettura di un archivio già danneggiato.

Un nuovo `lintDebug` ha confermato 15 avvisi SmallSp nei layout dei widget. Le immagini decorative non ricevono descrizioni ridondanti, il simbolo + usa una risorsa e l'assenza di credenziali Google è gestita esplicitamente; i test automatici per i tre layout dei widget sono passati sull'Honor. Non aumentare indiscriminatamente i testi senza verificare ritaglio, contrasto e leggibilità dei tre widget. Questi ultimi interventi sono stati compilati e installati sul Motorola dopo il collaudo descritto sopra: l'utente conferma che attività e widget sono presenti e funzionano anche nell'ultima versione.

Su segnalazione dell'utente sono stati ingranditi i testi del widget grande 3×3, lasciando invariati gli altri due. La release è stata compilata, i test unitari sono passati e l'aggiornamento è stato installato sul Motorola. L'utente conferma che il risultato è leggibile.
