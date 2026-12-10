# 2. Classi Networking Java

## Introduzione
Il package `java.net` fornisce le classi necessarie per la programmazione di rete in Java. Conoscere le classi principali, il loro ruolo e le loro relazioni permette di scegliere subito lo strumento giusto: `Socket` per una connessione TCP, `DatagramSocket` per UDP, `InetAddress` per i nomi e gli indirizzi, `URI`/`URL` per le risorse web. Questa guida fa da mappa per i moduli successivi, dove ciascuna classe verrà usata in dettaglio.

## Teoria

### Panoramica di java.net

Il package `java.net` contiene alcune decine di classi, che si possono raggruppare per funzione.

| Categoria | Classi | A cosa servono |
|---|---|---|
| TCP | `Socket`, `ServerSocket` | Connessione affidabile a stream: client e server |
| UDP | `DatagramSocket`, `DatagramPacket`, `MulticastSocket` | Invio e ricezione di messaggi indipendenti (datagrammi), anche a gruppi |
| Indirizzi | `InetAddress`, `Inet4Address`, `Inet6Address`, `InetSocketAddress`, `NetworkInterface` | Indirizzi IP, risoluzione DNS, endpoint IP+porta, schede di rete |
| Risorse web | `URI`, `URL`, `URLConnection`, `HttpURLConnection` | Identificare e scaricare risorse; per HTTP moderno si usa `java.net.http.HttpClient` (JDK 11+) |
| Eccezioni | `UnknownHostException`, `ConnectException`, `SocketTimeoutException`, `BindException`, `SocketException` | Errori specifici delle operazioni di rete (tutte sottoclassi di `IOException`) |

**Definizioni chiave**
- **Endpoint**: coppia *indirizzo IP + porta*; in Java è rappresentato da `InetSocketAddress`.
- **Socket di ascolto**: il `ServerSocket`, che attende le connessioni con `accept()`.
- **Socket di connessione**: il `Socket` restituito da `accept()` (lato server) o creato dal client.
- **Datagramma**: un messaggio UDP autonomo, contenuto in un `DatagramPacket` insieme all'indirizzo del destinatario o del mittente.

### Gerarchia delle classi

```
Object
├── Socket                       (implements Closeable)
│   └── SSLSocket                (javax.net.ssl, astratta)
├── ServerSocket                 (implements Closeable)
├── DatagramSocket               (implements Closeable)
│   └── MulticastSocket
├── DatagramPacket               (final)
├── SocketAddress                (astratta)
│   └── InetSocketAddress
├── InetAddress                  (non astratta, ma senza costruttori pubblici:
│   ├── Inet4Address              si ottiene con metodi statici come getByName)
│   └── Inet6Address
├── NetworkInterface             (final)
├── URI                          (final)
└── URL                          (final)
```

Poiché `Socket`, `ServerSocket` e `DatagramSocket` implementano `Closeable`, si usano nel **try-with-resources**, che li chiude anche in caso di eccezione.

### Flusso di lavoro tipico

```mermaid
sequenceDiagram
    participant C as Client (Socket)
    participant S as Server (ServerSocket)
    S->>S: new ServerSocket(porta)
    C->>S: new Socket(host, porta) — handshake TCP
    S->>S: accept() restituisce un nuovo Socket
    C->>S: getOutputStream().write(...)
    S->>C: getOutputStream().write(...)
    C->>S: close()
```

Per UDP non c'è connessione: entrambi i lati creano un `DatagramSocket`, il mittente chiama `send(packet)` e il destinatario `receive(packet)`.

### Le classi in pratica

```java
// Risoluzione di un nome: può lanciare UnknownHostException
InetAddress ip = InetAddress.getByName("www.example.com");

// Endpoint IP + porta
InetSocketAddress endpoint = new InetSocketAddress("localhost", 8080);

// Client TCP con timeout di connessione e di lettura
try (Socket socket = new Socket()) {
    socket.connect(endpoint, 5000);   // max 5 s per l'handshake
    socket.setSoTimeout(10000);       // max 10 s per ogni lettura
}

// Server TCP
try (ServerSocket server = new ServerSocket(8080)) {
    Socket client = server.accept(); // bloccante
}

// UDP
try (DatagramSocket udp = new DatagramSocket()) {
    byte[] dati = "ciao".getBytes(StandardCharsets.UTF_8);
    udp.send(new DatagramPacket(dati, dati.length, endpoint));
}

// URI e URL: new URL(String) è deprecato dal JDK 20
URL url = URI.create("https://www.example.com/index.html").toURL();
```

## 🔗 Esempi di Riferimento

- [Esempio 01: Panoramica API](./esempi/PanoramicaAPI.java) - Usa in un solo programma `InetAddress`, `ServerSocket`/`Socket` su loopback, `DatagramSocket` e `URI`, senza server esterni. Possibile output:
  ```text
  == InetAddress ==
  localhost -> 127.0.0.1 (Inet4Address, loopback=true)
  == ServerSocket e Socket (TCP) ==
  Server in ascolto su localhost/127.0.0.1:41243
  Client: locale /127.0.0.1:54662 -> remoto localhost/127.0.0.1:41243
  Server: accettata connessione da /127.0.0.1:54662
  == DatagramSocket e DatagramPacket (UDP) ==
  Ricevuti 5 byte da /127.0.0.1:56837: "ciao!"
  == URI e URL ==
  schema=https host=www.example.com porta=8443 percorso=/api/dati query=x=1
  URL: https://www.example.com:8443/api/dati?x=1
  ```
- [Esempio 02: Test Ambiente](./esempi/TestAmbiente.java) - `NetworkInterface` e risoluzione DNS con `InetAddress.getAllByName`.

## 💡 Best Practices, Tips & Tricks

- Usa **try-with-resources** per ogni socket: la chiusura è garantita anche se si verifica un'eccezione.
- Imposta sempre un **timeout**: `connect(endpoint, ms)` per la connessione e `setSoTimeout(ms)` per le letture.
- Indica la **codifica** quando converti tra testo e byte (`StandardCharsets.UTF_8`).
- Cattura le eccezioni **specifiche** prima di `IOException`, per dare messaggi utili (host sconosciuto, connessione rifiutata, timeout).
- Per HTTP preferisci `java.net.http.HttpClient` a `HttpURLConnection`.

⚠️ **Errori comuni da evitare**:
- Confondere `ServerSocket` (ascolta) con il `Socket` restituito da `accept()` (comunica).
- Usare `new URL(String)` (deprecato) invece di `URI.create(...).toURL()`.
- Dimenticare che `InetAddress.getByName` può bloccarsi in attesa del DNS.

## 🧠 Verifica dell'Apprendimento

### Domande a Scelta Multipla

1. **Quale classe rappresenta un endpoint formato da indirizzo IP e porta?**  
    a) `InetAddress`  
    b) `InetSocketAddress`  
    c) `NetworkInterface`

2. **Cosa restituisce `ServerSocket.accept()`?**  
    a) Un nuovo `Socket` collegato al client  
    b) Un `DatagramPacket`  
    c) L'indirizzo del client come stringa

3. **Come si ottiene un oggetto `InetAddress`?**  
    a) Con `new InetAddress("192.168.1.1")`  
    b) Con un metodo statico come `InetAddress.getByName(...)`  
    c) Solo tramite `NetworkInterface`

### Risposte alle Domande
1. **Risposta corretta: b)** `InetSocketAddress` unisce IP (o nome) e porta; `InetAddress` contiene solo l'indirizzo.
2. **Risposta corretta: a)** `accept()` crea un socket di connessione dedicato al client, mentre il `ServerSocket` resta in ascolto.
3. **Risposta corretta: b)** `InetAddress` non ha costruttori pubblici: si usano `getByName`, `getAllByName`, `getLocalHost`, `getLoopbackAddress`.

### Proposte di Esercizi
- *Esercizio 1 (Facile):* Scrivi un programma che riceve un nome host da riga di comando e stampa tutti i suoi indirizzi IPv4 e IPv6.
- *Esercizio 2 (Intermedio):* Elenca le interfacce di rete attive con nome, MTU e indirizzi, distinguendo loopback e interfacce virtuali.
- *Esercizio 3 (Avanzato):* Estendi `PanoramicaAPI` in modo che client e server TCP si scambino una riga di testo UTF-8 e misurino il tempo di andata e ritorno.

## Navigazione del Corso
- [📑 Torna all'Indice del Corso](../README.md)
- [⬅️ Guida Precedente](01-Setup-Ambiente-Sviluppo.md)
- [➡️ Guida Successiva](03-Strumenti-Debug-Networking.md)
