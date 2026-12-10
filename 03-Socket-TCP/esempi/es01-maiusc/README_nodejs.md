# Server TCP Java e Node.js — Conversione in Maiuscolo

I file della cartella scambiano **una sola richiesta e una risposta per connessione**, terminate da newline e codificate in UTF-8. Il server Java termina dopo un client; quello Node.js resta in ascolto. Non avviarli contemporaneamente: usano entrambi la porta **8765**.

In TCP gli eventi `data` contengono porzioni dello stream: il server e il client Node.js accumulano i dati fino al newline, senza assumere che un evento corrisponda a un messaggio. Anche le estensioni sotto devono conservare questo accumulatore; usare `readline.createInterface({input: socket})` è un'altra possibilità.

## File

| File | Ruolo |
|---|---|
| [TcpServer.java](TcpServer.java) | Server Java: una riga, una risposta, poi termina |
| [TcpClient.java](TcpClient.java) | Client Java: invia `Ciao dal client!` |
| [TcpServer.js](TcpServer.js) | Server Node.js equivalente, resta in ascolto |
| [TcpClient.js](TcpClient.js) | Client Node.js: invia `Ciao dal client Node.js!` |

Le versioni sono interoperabili: il client Java funziona con il server Node.js e viceversa.

## Prerequisiti

- JDK 11 o successivo per i file Java
- Node.js (qualsiasi versione LTS recente) per i file JavaScript, senza `npm install`

## Esecuzione

### 1. Avviare il server Node.js

In un terminale, dalla cartella dell'esempio (su Linux i nomi dei file distinguono maiuscole e minuscole):

```bash
node TcpServer.js
```

Output atteso:
```text
Server in ascolto sulla porta 8765
```

Il server non stampa altro: le connessioni dei client non producono messaggi.

### 2. Avviare il client

In un altro terminale:

```bash
node TcpClient.js
```

Output atteso del client:
```text
Risposta ricevuta: Risposta dal server: CIAO DAL CLIENT NODE.JS!
```

Con il client Java (`javac -encoding UTF-8 TcpClient.java && java TcpClient`):
```text
Risposta dal server: Risposta dal server: CIAO DAL CLIENT!
```

### 3. Usare il server Java

```bash
javac -encoding UTF-8 TcpServer.java
java TcpServer
```

Dopo la connessione di un client il server Java stampa:
```text
Server in ascolto sulla porta 8765...
Connessione stabilita con il client!
Messaggio ricevuto: Ciao dal client Node.js!
```
e termina. Le prime due righe compaiono solo dopo `accept()`, cioè quando il client si è già collegato.

## Test con telnet o netcat

Puoi anche provare il server con un client generico:

```bash
# Con netcat: invia una riga e mostra la risposta
echo "hello world" | nc localhost 8765
```

Output atteso:
```text
Risposta dal server: HELLO WORLD
```

Con `telnet localhost 8765` scrivi una riga e premi Invio: ricevi la stessa risposta, poi il server chiude la connessione.

## Differenze Java vs Node.js

### Java (TcpServer.java)
```java
ServerSocket serverSocket = new ServerSocket(8765);
Socket clientSocket = serverSocket.accept();
BufferedReader in = new BufferedReader(new InputStreamReader(clientSocket.getInputStream(), java.nio.charset.StandardCharsets.UTF_8));
PrintWriter out = new PrintWriter(clientSocket.getOutputStream(), true, java.nio.charset.StandardCharsets.UTF_8);
String message = in.readLine();                 // Blocca fino al newline (o null a EOF)
out.println("Risposta dal server: " + message.toUpperCase());
```

### Node.js (TcpServer.js, semplificato)
```javascript
const server = net.createServer((socket) => {
    socket.setEncoding('utf8');
    let pending = '';
    socket.on('data', (chunk) => {                 // Una porzione dello stream, non un messaggio
        pending += chunk;
        const end = pending.indexOf('\n');
        if (end !== -1) {                          // Riga completa
            const message = pending.slice(0, end).replace(/\r$/, '');
            socket.end('Risposta dal server: ' + message.toUpperCase() + '\n');
        }
    });
});
server.listen(8765);
```

## Caratteristiche

### Versione Java
- ✅ Usa `try-with-resources` per gestione automatica risorse
- ✅ Gestisce una connessione alla volta (single-threaded)
- ✅ Chiusura automatica delle risorse

### Versione Node.js
- ✅ Event-driven (listeners per eventi)
- ✅ Asincrono e non-bloccante
- ✅ Può gestire multiple connessioni concorrenti
- ✅ Gestione eventi: `data`, `end`, `error`, `close`

## Estensioni

### Server Multi-Client (Node.js)

Il server Node.js gestisce già più connessioni contemporanee; questa variante risponde a **ogni** riga invece di chiudere dopo la prima, e conta i client collegati:

```javascript
const net = require('net');
const clients = new Set();

const server = net.createServer((socket) => {
    clients.add(socket);
    console.log(`Connessioni attive: ${clients.size}`);
    
    socket.setEncoding('utf8');
    let pending = '';
    socket.on('data', data => {
        pending += data;
        let end;
        while ((end = pending.indexOf('\n')) !== -1) {
            const message = pending.slice(0, end).replace(/\r$/, '');
            pending = pending.slice(end + 1);
            socket.write('Risposta: ' + message.toUpperCase() + '\n');
        }
    });
    
    socket.on('end', () => {
        clients.delete(socket);
        console.log(`Connessioni attive: ${clients.size}`);
    });
});

server.listen(8765);
```

### Versione con readline (input interattivo)

Questo client invia più righe sulla stessa connessione: usalo con il **server multi-client** qui sopra, perché `TcpServer.js` e `TcpServer.java` chiudono dopo la prima risposta.

```javascript
// tcpClientInteractive.js
const net = require('net');
const readline = require('readline');

const client = new net.Socket();
const rl = readline.createInterface({
    input: process.stdin,
    output: process.stdout
});

client.connect(8765, 'localhost', () => {
    console.log('Connesso! Scrivi un messaggio:');
    
    rl.on('line', (input) => {
        if (input.toLowerCase() === 'quit') {
            client.end();
            rl.close();
            return;
        }
        client.write(input + '\n');
    });
});

client.setEncoding('utf8');
let pending = '';
client.on('data', (chunk) => {
    pending += chunk;
    let end;
    while ((end = pending.indexOf('\n')) !== -1) {   // Stampa solo righe complete
        console.log(pending.slice(0, end));
        pending = pending.slice(end + 1);
    }
    rl.prompt();
});

client.on('close', () => {
    console.log('Disconnesso');
    process.exit(0);
});
```

## Confronto Performance

| Caratteristica | Java | Node.js |
|---------------|------|---------|
| Modello negli esempi base | Un solo thread, una richiesta | Event loop, più connessioni |
| Concorrenza negli esempi base | Un client, poi il server termina | Più connessioni tramite eventi |
| I/O | Blocking | Non-blocking |
| Memoria | Maggiore (thread stack) | Minore (event-loop) |
| Scalabilità | Limitata da thread | Alta (migliaia di connessioni) |

## Note

- La versione Node.js è naturalmente **asincrona** e **non-bloccante**
- Con I/O bloccante Java può usare un thread per client; un’alternativa è Java NIO, fuori da questo esempio
- Node.js gestisce facilmente **migliaia di connessioni** concorrenti grazie all'event-loop
- Entrambe le versioni usano la porta **8765** per compatibilità

## Prossimi Passi

1. Implementare un server multi-threaded in Java
2. Aggiungere persistenza dei messaggi
3. Implementare un protocollo di comunicazione più complesso
4. Aggiungere autenticazione client
5. Implementare broadcast a tutti i client connessi
