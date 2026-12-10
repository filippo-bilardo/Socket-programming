# 8. UDP: misurare prestazioni e perdita

## Introduzione
Ottimizzare richiede una misura ripetibile. Il throughput dipende da hardware, kernel, JVM, rete, dimensioni dei messaggi e costo del servizio. Non esiste una soglia di pacchetti al secondo garantita da UDP o da questo corso.

## Teoria

### Grandezze da distinguere

| Misura | Significato |
| --- | --- |
| Richieste inviate | Datagrammi accettati dallo stack locale del generatore |
| Risposte valide | Risposte riconosciute per identificativo e contenuto |
| Richieste senza risposta valida | Timeout, errori ICMP o risposte non corrispondenti; non identificano da soli il punto di perdita |
| RTT | Tempo fra invio di una richiesta e ricezione della sua risposta valida |
| Tempo di elaborazione | Intervallo nel solo server, diverso dall'RTT |
| Throughput | Byte o messaggi nell'unità di tempo, indicando sempre cosa viene contato |

“Non risposto entro il timeout” non equivale a “perso definitivamente”. Un datagramma UDP non contiene un contatore di sequenza del trasporto: per misurare duplicati e riordino bisogna aggiungerlo al protocollo applicativo.

### L'esempio con DatagramChannel

[HighPerformanceUDPServer.java](esempi/HighPerformanceUDPServer.java) usa un [DatagramChannel](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/nio/channels/DatagramChannel.html) non bloccante e un Selector. Riusa un buffer diretto da 1401 byte e limita a 50 ricezioni ciascun giro; scarta messaggi applicativi oltre 1400 byte.

Un buffer diretto può non esporre un array: `ByteBuffer.allocateDirect(...).array()` può lanciare UnsupportedOperationException. Il canale legge direttamente nel ByteBuffer. Un buffer su heap, invece, può essere usato come array con DatagramSocket. Sono approcci diversi: non avvolgere l'array in un nuovo ByteBuffer e fingere di restituire al pool lo stesso oggetto diretto acquisito.

Il buffer di ricezione viene riusato soltanto dal thread dell'event loop. La risposta viene costruita ed inviata prima della ricezione seguente: non c'è una coda illimitata che trattiene riferimenti a dati modificabili. La versione di esempio alloca ancora stringhe e risposte: non è “zero allocation”.

In modalità non bloccante send può restituire zero: la risposta viene contata come scartata. receive restituisce null se non ci sono datagrammi, mentre un datagramma vuoto restituisce un mittente valido e un buffer senza payload. La chiusura del canale sblocca l'arresto; non occorre fare polling ogni millisecondo con un socket bloccante.

### Comandi del servizio

| Richiesta UTF-8 | Risposta |
| --- | --- |
| PING | PONG |
| ECHO testo | ECHO: testo |
| TIME | TIME seguito da epoch millisecondi |
| STATS | Contatori rx, tx e scartati |
| LOAD n | Risultato di un calcolo, con n fra 0 e 100000 |
| QUIT | BYE; il server resta disponibile agli altri client |

Le statistiche sono osservate dal thread del server e non costituiscono una promessa di prestazioni. `scartati` conta i rifiuti applicativi e le risposte non inviate; non include pacchetti mai consegnati dall'OS all'applicazione.

### Benchmark ripetibile

Dalla cartella esempi:

```sh
javac -encoding UTF-8 HighPerformanceUDPServer.java
java HighPerformanceUDPServer server 8888
```

In un altro terminale:

```sh
java HighPerformanceUDPServer loadtest localhost 8888 2 20 3
```

Parametri: host, porta, worker, **rate totale desiderato** in richieste al secondo, durata in secondi. Il rate deve essere almeno il numero dei worker. La divisione distribuisce anche il resto: 21 richieste al secondo su 2 worker significa rate 11 e 10, non 10 e 10.

Ogni worker attende una risposta prima di spedire la richiesta successiva. Il generatore è quindi un test request/response a rate massimo desiderato, non un generatore open-loop che garantisce quel rate sotto perdita o RTT elevato. I messaggi includono worker e sequenza; risposte tardive non corrispondenti non sono contate come successi. Le pause non recuperano i ritardi con raffiche.

Il processo termina anche quando il server non risponde; non attende una barriera che potrebbe restare incompleta dopo un errore di inizializzazione. Le risorse sono chiuse al termine di ciascun worker.

### Metodo di confronto

1. Registra OS, JDK, tipo di rete, host, dimensione e durata del test.
2. Esegui un riscaldamento e almeno tre misure della stessa configurazione.
3. Cambia una variabile alla volta: rate, numero di worker, payload o carico del server.
4. Riporta mediana, variazione e richieste senza risposta valida; non scegliere soltanto il risultato migliore.
5. Ripeti fra due host per separare il caso loopback dal comportamento della LAN.

I buffer kernel impostati con SO_RCVBUF/SO_SNDBUF sono richieste e possono essere limitati dal sistema. Un buffer di ricezione più grande può ridurre alcuni drop ma aumenta anche l'accodamento. Leggi i valori effettivi e osserva il carico CPU prima di cambiare la configurazione. Le modifiche sysctl, firewall o routing richiedono l'amministratore del laboratorio; non sono passaggi richiesti agli studenti senza privilegi.

## 🔗 Esempi di Riferimento

- [Esempio 01: HighPerformanceUDPServer](esempi/HighPerformanceUDPServer.java) - Server con `DatagramChannel` e `Selector`, più un generatore di carico. Con `server 8888` in un terminale e `loadtest localhost 8888 2 20 3` nell'altro, il generatore stampa un riepilogo simile a (i valori dipendono dal PC):
  ```text
  RISULTATO inviati=60 ricevuti=60 senza_risposta_valida=0 rtt_medio_us=1249.9
  ```
- [Esempi e comandi del modulo](esempi/README.md) - Elenco completo degli esempi UDP.

## 💡 Best Practices, Tips & Tricks

- Dichiara sempre **cosa misuri** (richieste, byte, risposte valide) e in quale configurazione.
- Ripeti ogni misura più volte e riporta la **mediana**, non il risultato migliore.
- Cambia **una variabile alla volta**.
- Separa le prove su loopback da quelle fra due host della LAN.
- Leggi i valori effettivi di `SO_RCVBUF`/`SO_SNDBUF`: il sistema può ridurre quelli richiesti.

⚠️ **Errori comuni da evitare**:
- Confondere RTT applicativo con latenza di rete in una sola direzione.
- Ottimizzare (pool di buffer, buffer diretti) senza una misura prima e dopo.
- Lanciare carichi elevati su reti condivise senza autorizzazione.

## 🧠 Verifica dell'Apprendimento

### Domande a Scelta Multipla

1. **Che cosa misura il benchmark di `HighPerformanceUDPServer`?**  
    a) La latenza di rete in una sola direzione  
    b) L'RTT applicativo fra richiesta e risposta valida  
    c) Il tempo di elaborazione del solo server

2. **Una richiesta non ha ricevuto risposta entro il timeout. Come va classificata?**  
    a) Persa definitivamente  
    b) Senza risposta valida: il punto e la causa della perdita non sono noti  
    c) Duplicata

3. **Un risultato ottenuto su localhost descrive le prestazioni sulla LAN?**  
    a) Sì, se il test è ripetuto tre volte  
    b) Sì, perché il codice è lo stesso  
    c) No: il loopback non attraversa scheda di rete, cavi e switch

### Risposte alle Domande
1. **Risposta corretta: b)** Ogni worker misura il tempo fra l'invio di una richiesta e la ricezione della risposta corrispondente.
2. **Risposta corretta: b)** La richiesta, la risposta o entrambe possono essere andate perse, oppure la risposta può arrivare in ritardo.
3. **Risposta corretta: c)** Va ripetuto fra due host per osservare il comportamento della rete reale.

### Proposte di Esercizi
- *Esercizio 1 (Facile):* Esegui tre volte il benchmark con 2 worker e 20 richieste al secondo e riporta mediana e variazione dell'RTT.
- *Esercizio 2 (Intermedio):* Raddoppia il rate più volte e trova a quale valore compaiono richieste senza risposta valida; documenta la configurazione.
- *Esercizio 3 (Avanzato):* Ripeti le misure fra due PC del laboratorio, usando il comando `LOAD n` per aumentare il costo del server, e confronta con i risultati su loopback.

## Navigazione del Corso
- [📑 Torna all'Indice del Corso](../README.md)
- [⬅️ Guida Precedente](07-Socket-UDP-Fondamenti.md)
- [➡️ Guida Successiva](../06-Socket-Multicast-Broadcast/09-Concetti-Multicast.md)
