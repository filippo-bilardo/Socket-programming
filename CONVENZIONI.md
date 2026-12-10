# 📐 Convenzioni del corso

Questo documento raccoglie le regole comuni a guide, esempi ed esercizi. Consultalo quando un programma non compila, quando una porta è occupata o quando non ricordi come terminare un client.

## Ambiente

| Voce | Convenzione |
|---|---|
| JDK | **21 LTS** consigliato. Gli esempi di rete funzionano dal JDK 11; i thread virtuali del modulo 04 richiedono il JDK 21 |
| Compilazione | `javac -encoding UTF-8 *.java` dalla cartella del singolo esempio |
| Esecuzione | `java NomeClasse [argomenti]` dalla stessa cartella |
| Codifica | Sorgenti, testo in rete e console in **UTF-8**: indica sempre `StandardCharsets.UTF_8` negli stream di testo. Per la console Windows vedi [Setup](02-Ambiente-Sviluppo/01-Setup-Ambiente-Sviluppo.md#console-e-caratteri-utf-8) |
| Node.js | Facoltativo, solo per le prove fra linguaggi; nessun `npm install` |
| Host | Le prove usano `localhost`/`127.0.0.1`. Scansioni e catture si fanno solo su host propri o autorizzati |

Più cartelle riusano gli stessi nomi di classe (`TcpServer`, `TcpClient`, `Sender`, ...): **non compilare insieme file di cartelle diverse**.

## Struttura delle guide

Ogni guida teorica (`NN-Titolo.md`) segue lo schema:

1. `# N. Titolo`
2. `## Introduzione` — perché l'argomento è importante
3. `## Teoria` — definizioni, flusso di lavoro, classi Java coinvolte
4. `## 🔗 Esempi di Riferimento` — link agli esempi con breve descrizione e possibile output
5. `## 💡 Best Practices, Tips & Tricks` — consigli ed errori comuni
6. `## 🧠 Verifica dell'Apprendimento` — domande a scelta multipla, risposte, proposte di esercizi
7. `## Navigazione del Corso` — indice, guida precedente e guida successiva

## Intestazione dei file di esempio

```java
/**
 * Nome dell'Esempio: ...
 * Guida di Riferimento: NN-Titolo.md
 *
 * Obiettivo: cosa dimostra il codice (1-2 righe).
 *
 * Spiegazione:
 * 1. Punto chiave 1.
 * 2. Punto chiave 2.
 *
 * Avvio: java NomeClasse [argomenti]
 *
 * Output atteso:
 *   ... (quando è più lungo di una riga)
 *
 * @author Socket Programming Course
 * @version 1.0
 */
```

L'output atteso riporta valori d'esempio per porte effimere, orari e indirizzi, che cambiano a ogni esecuzione.

## Porte usate dagli esempi

Usa porte superiori a 1024 (non servono privilegi). Se una porta è occupata, cambiala **sia nel server sia nel client**.

| Porta | Uso |
|---|---|
| 1313 | 05-c Daytime UDP |
| 2223 | 03-b HelloServer HTTP |
| 5000 | 04-a esercizio, es04 parte B (varianti a righe), guide CLI del modulo 02 |
| 7777 | 04-b Dispenser |
| 8080 | 03 es02-completo, 04 es02-Runnable/Runnable2, ConnectionPoolServer, CustomProtocolChat |
| 8698 | 04 es01-Thread, 05-a UDP |
| 8765 | 03 es01-maiusc, 03-a EchoService, 04 es03-Lambda, es06-ServerWeb, esempi Python 02/03 |
| 8840 / 8841 | 01 ServerIterativo / ServerConcorrente |
| 8844 | 03-d Calcolatrice remota |
| 8888 | 04-c Prenotazioni, 05 HighPerformanceUDPServer |
| 9876 | 04 es04 parte A (echo di byte), 05-b Echo UDP |
| 9999 | 04-d chat ed es05, 05 EchoUDP |
| 12345 | Esempi Python del modulo 01 |

Il modulo 06 usa porte dedicate (UDP), tutte con gruppi in `239.255.0.0/16` e TTL 1:

| Porta | Uso nel modulo 06 |
|---|---|
| 6000 | Esempi multicast `239.255.0.1` (Java, Node.js, NIO) |
| 6010 | Esercizio a, gruppo `239.255.0.10` |
| 6020 | Esercizio b (chat), gruppo `239.255.0.3` |
| 6030 | Esercizio d (sensori), gruppo `239.255.0.4` |
| 6100 | Esempi broadcast |
| 6200 | Discovery broadcast (esempio ed esercizio c) |
| 6201 | Annunci di servizio, gruppo `239.255.0.2` |

TCP e UDP hanno spazi di porte separati: un server TCP e uno UDP possono usare lo stesso numero contemporaneamente.

## Come terminare client e server

| Esempio | Comando di uscita del client | Note |
|---|---|---|
| 01 es01 (ServerIterativo/Concorrente) | `quit` | Il server risponde con "Arrivederci" |
| 03-a EchoService | `quit` | Anche il server termina dopo `quit` |
| 03-d Calcolatrice | `QUIT` (maiuscole indifferenti) | Il server risponde `CHIUSURA: ...` e termina |
| 04 es01-Thread | `end` | Protocollo binario `writeUTF`/`readUTF` |
| 04 es02/es03 | `quit` | Chiusura locale; il server rileva EOF |
| 04-a esercizio | `exit` | Solo nella variante con ciclo |
| 04-d chat, es05 | `/quit` | `/list` elenca gli utenti |
| CustomProtocolChat, ConnectionPoolServer | `quit` | |
| 05 EchoUDP | `quit` | Locale: non viene inviato al server |
| 05-b Echo UDP, 06 esercizio a | `bye` | Viene inviato e riceve l'echo / termina i ricevitori |
| 06 esercizio b (chat) | `/quit` | Comando locale: chiude solo la propria istanza |

In ogni client interattivo anche **EOF da tastiera** (Ctrl+D su Linux/macOS, Ctrl+Z e Invio su Windows) termina la sessione. I server si arrestano con **Ctrl+C**.
