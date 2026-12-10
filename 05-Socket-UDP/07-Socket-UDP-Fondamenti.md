# 7. Socket UDP in Java

## Introduzione
In Java la comunicazione UDP si basa su due classi: [DatagramSocket](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/net/DatagramSocket.html), il punto di invio e ricezione associato a una porta, e [DatagramPacket](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/net/DatagramPacket.html), che contiene i byte del messaggio insieme all'indirizzo e alla porta del destinatario o del mittente. Non ci sono stream né `accept()`: ogni `send` spedisce un datagramma e ogni `receive` ne restituisce uno. Questa guida mostra mittente e ricevitore, echo con timeout, gestione del troncamento e due esempi DNS.

Prerequisiti: [protocollo UDP](06-Il-protocollo-UDP.md), JDK 11+ e un terminale.

## Teoria

### Un mittente e un ricevitore

Il [mittente Java](esempi/01.01-unicast-java/UdpSender.java) apre una porta locale effimera, codifica una stringa UTF-8 e invia un DatagramPacket al ricevitore. La lunghezza da trasmettere è **il numero di byte**, non `String.length()`: i caratteri accentati e altri caratteri Unicode possono occupare più byte.

Il [ricevitore Java](esempi/01.01-unicast-java/UdpReceiver.java) associa un socket alla porta 9876. `receive()` è bloccante e imposta indirizzo/porta del mittente e lunghezza effettiva nel pacchetto. La conversione in stringa deve considerare offset e lunghezza, non l'intero array.

Dalla cartella dell'esempio:

```sh
javac -encoding UTF-8 UdpSender.java UdpReceiver.java
java UdpReceiver 9876
```

In un altro terminale:

```sh
java UdpSender localhost 9876 "Caffè e UDP"
```

Il ricevitore termina dopo il primo datagramma. Le [versioni Node.js](esempi/01.01-unicast-java/README.md) usano lo stesso protocollo e possono essere incrociate con quelle Java. Nessuna dipendenza npm è necessaria.

### Richiesta e risposta

Nell'[echo completo](esempi/01.02-EchoUdp/README.md), il server risponde all'indirizzo/porta contenuti nella richiesta. Il payload della risposta coincide esattamente con quello della richiesta: non aggiunge prefissi né timestamp.

Il client conserva indirizzo e porta del peer e valida la sorgente di ogni risposta entro una deadline di 2 secondi. Usa un socket non connesso e una destinazione esplicita anche per i datagrammi vuoti. Invia un solo messaggio per volta; un timeout termina la sessione o viene propagato al chiamante. La stringa `quit` è un comando locale dell'interfaccia interattiva; non arresta il server.

```sh
javac -encoding UTF-8 EchoUDP.java
java EchoUDP server 9999
```

In un altro terminale, dalla stessa cartella:

```sh
java EchoUDP client localhost 9999 "prova"
```

Ometti l'ultimo argomento per leggere messaggi da tastiera. In modalità interattiva una riga vuota produce un datagramma vuoto valido. Ctrl+C arresta il server; il metodo `stop()` chiude il socket per sbloccare receive.

### Capacità del pacchetto e troncamento

`receive()` aggiorna la lunghezza del DatagramPacket. Se riusi lo stesso oggetto per una nuova ricezione, ripristina la capacità con `packet.setLength(buffer.length)`; altrimenti un messaggio breve può limitare la ricezione successiva più lunga. Una nuova istanza DatagramPacket a ogni iterazione è un'alternativa.

Negli esempi testuali il massimo applicativo è 1024 byte. Un buffer di 1025 byte consente di riconoscere e scartare anche un datagramma più grande: ricevere 1025 byte basta a sapere che il limite è stato superato, anche se il messaggio originale era ancora più grande. Non ricomporre il resto con una seconda receive: il resto del datagramma troncato è perso.

### Timeout, errori e risorse

- `setSoTimeout(ms)` richiede un valore positivo per limitare l'attesa; zero significa attesa senza limite.
- `SocketTimeoutException` non distingue perdita della richiesta, perdita della risposta o ritardo del servizio.
- `PortUnreachableException` può comparire con un socket UDP connesso se arriva un errore ICMP; non è una notifica di disconnessione affidabile.
- `close()` sul socket locale sblocca una receive in un altro thread con un errore di socket. Il thread deve riconoscere l'arresto previsto.
- Usa try-with-resources anche quando un'eccezione interrompe la comunicazione. Lo stato condiviso di un server va protetto separatamente dai socket.

Non riusare in parallelo lo stesso DatagramPacket o lo stesso array modificabile fra il thread ricevitore e worker: copia i byte effettivi prima di consegnarli ad altri thread, oppure trasferisci la proprietà del buffer e riciclalo soltanto al termine dell'elaborazione.

### DNS: due esempi diversi

[SimpleDNSResolver](esempi/SimpleDNSResolver.java) usa `InetAddress.getByName`: è il resolver del sistema, che può consultare hosts, cache e servizi DNS. Non illustra un pacchetto DNS UDP costruito dall'applicazione.

[SimpleDNSQuery](esempi/SimpleDNSQuery.java) costruisce invece una query binaria DNS A/IN: ID casuale, header, etichette, QTYPE e QCLASS. Collega il socket al server scelto, controlla ID, QR, RCODE, troncamento e limiti del pacchetto, percorre le risposte e cerca un record A anche dopo un CNAME. Legge nomi compressi senza assumere che ogni nome occupi due byte.

```sh
javac -encoding UTF-8 SimpleDNSResolver.java SimpleDNSQuery.java
java SimpleDNSResolver localhost
java SimpleDNSQuery example.com 8.8.8.8 53
```

L'ultimo comando richiede accesso al DNS indicato; in laboratorio il docente può fornire un altro server. Il parser è un esempio limitato: non è un resolver ricorsivo completo, non valida DNSSEC e segnala TC come necessità di fallback TCP, senza implementarlo. L'esempio segue il formato della [RFC 1035](https://www.rfc-editor.org/rfc/rfc1035.html); il limite storico di 512 byte non è un limite universale del DNS moderno.

### Prove da eseguire

1. Invia “è”, una riga breve e una più lunga, verificando tutti i byte e la lunghezza.
2. Confronta Java→Java, Node→Node, Java→Node e Node→Java.
3. Prova payload vuoto, 1024 byte e 1025 byte: il primo è valido, il massimo è accettato e quello oltre limite è scartato.
4. Invia da due client e controlla che le risposte tornino ai rispettivi endpoint.
5. Avvia un client senza servizio, osservando timeout/ICMP senza attese infinite.
6. Arresta il server mentre attende dati e verifica che termini.

## 🔗 Esempi di Riferimento

- [Esempio 01: Mittente e ricevitore](esempi/01.01-unicast-java/README.md) - `UdpSender`/`UdpReceiver` in Java e Node.js, interoperabili.
- [Esempio 02: Echo UDP](esempi/01.02-EchoUdp/README.md) - Server e client con deadline di 2 secondi. Possibile output:
  ```text
  server:  PRONTO 9999
  client:  ECHO prova
  ```
- [Esempio 03: SimpleDNSResolver](esempi/SimpleDNSResolver.java) e [SimpleDNSQuery](esempi/SimpleDNSQuery.java) - Risoluzione tramite il sistema operativo e query DNS binaria costruita a mano.
- [Esercizi a, b, c](esercizi/README.md) - Invio/ricezione, echo e Daytime.

## 💡 Best Practices, Tips & Tricks

- Calcola la lunghezza del pacchetto in **byte** (`data.length` dopo `getBytes(UTF_8)`), non con `String.length()`.
- Converti i dati ricevuti usando **offset e lunghezza** del pacchetto: `new String(p.getData(), p.getOffset(), p.getLength(), UTF_8)`.
- Prima di riusare un `DatagramPacket` ripristina la capacità con `setLength(buffer.length)`.
- Imposta sempre `setSoTimeout` nei client e decidi che cosa fare dopo un timeout.
- Rispondi all'indirizzo e porta **contenuti nel pacchetto ricevuto**, non a valori fissi.

⚠️ **Errori comuni da evitare**:
- Convertire in stringa l'intero buffer, ottenendo caratteri spuri dopo il messaggio.
- Condividere lo stesso array fra il thread ricevitore e i worker senza copiarlo.
- Attendere una risposta senza timeout: il client resta bloccato per sempre se il datagramma va perso.

## 🧠 Verifica dell'Apprendimento

### Domande a Scelta Multipla

1. **Quale lunghezza va passata a `new DatagramPacket(data, len, addr, port)` per il testo "Caffè" in UTF-8?**  
    a) 5, cioè `"Caffè".length()`  
    b) 6, cioè `data.length` dopo `getBytes(UTF_8)`  
    c) La dimensione del buffer di ricezione, per esempio 1024

2. **Dopo `receive(packet)` con un buffer troppo piccolo, dove si trova la parte eccedente del datagramma?**  
    a) Nella `receive` successiva  
    b) In un buffer del sistema operativo, da leggere con `available()`  
    c) È persa

3. **Il client riceve `SocketTimeoutException`. Che cosa sa con certezza?**  
    a) Che il server è spento  
    b) Che nessuna risposta valida è arrivata entro il tempo stabilito  
    c) Che la richiesta è andata persa

### Risposte alle Domande
1. **Risposta corretta: b)** "è" occupa 2 byte in UTF-8: la lunghezza corretta è quella in byte.
2. **Risposta corretta: c)** Ogni `receive` restituisce un datagramma; ciò che non entra nel buffer viene scartato.
3. **Risposta corretta: b)** Il timeout non distingue tra richiesta persa, risposta persa e server lento: l'esito è non noto.

### Proposte di Esercizi
- *Esercizio 1 (Facile):* Modifica `UdpReceiver` perché riceva 5 datagrammi invece di uno, riusando lo stesso `DatagramPacket`.
- *Esercizio 2 (Intermedio):* Aggiungi all'echo un contatore di sequenza `N|testo` e fai scartare al client le risposte con numero diverso da quello atteso.
- *Esercizio 3 (Avanzato):* Implementa nel client dell'echo fino a 3 ritrasmissioni con attesa crescente (500, 1000, 2000 ms) e misura quante richieste vanno a buon fine inviandole verso un server spento a intermittenza.

## Navigazione del Corso
- [📑 Torna all'Indice del Corso](../README.md)
- [⬅️ Guida Precedente](06-Il-protocollo-UDP.md)
- [➡️ Guida Successiva](08-UDP-Performance.md)
