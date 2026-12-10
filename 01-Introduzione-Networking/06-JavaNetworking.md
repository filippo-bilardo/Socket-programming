# 6. Java Networking: Indipendenza dalla Piattaforma e Funzionalità Ricche

## Introduzione
Java è stato progettato sin dall'inizio (1995) con il networking nel suo DNA. A differenza di altri linguaggi che richiedono librerie esterne o adattamenti specifici per piattaforma, Java offre un supporto nativo, robusto e **completamente indipendente dalla piattaforma** per lo sviluppo di applicazioni di rete. 🌐

## 🎯 La Filosofia "Write Once, Run Anywhere"

### Il Design Originale
```java
// Lo stesso codice Java funziona identicamente su:
// - Windows
// - macOS  
// - Linux
// - Unix
// - E qualsiasi altra piattaforma con JVM

Socket socket = new Socket("example.com", 80);
// Nessuna modifica necessaria per OS diversi!
```

### Confronto con Altri Linguaggi
| Linguaggio | Codice di rete portabile tra sistemi operativi | Supporto socket nella libreria standard |
|------------|------------------------|---------------------|
| **Java** | ✅ Sì, lo stesso bytecode gira su ogni JVM | ✅ `java.net`, `java.nio`, `java.net.http` |
| C/C++ | ⚠️ Parziale: API POSIX su Linux/macOS, Winsock su Windows (differenze da gestire) | ⚠️ Nessuna API socket nello standard C/C++: si usano le API del sistema operativo o librerie (es. Boost.Asio) |
| Python | ✅ Sì, richiede l'interprete | ✅ Modulo `socket`, `asyncio` |
| C# | ✅ Sì con .NET moderno (Windows, Linux, macOS) | ✅ `System.Net.Sockets` |
| Rust | ✅ Sì, ricompilando per ogni piattaforma | ✅ `std::net` (TCP/UDP); librerie per I/O asincrono (es. Tokio) |

Java non è l'unico linguaggio portabile: il suo punto di forza è che **lo stesso file
`.class`** funziona su ogni sistema con una JVM, senza ricompilare.

### Componenti di Networking Integrati in Java
```java
// TCP Networking
Socket clientSocket = new Socket(host, port);
ServerSocket serverSocket = new ServerSocket(port);

// UDP Networking  
DatagramSocket udpSocket = new DatagramSocket();
DatagramPacket packet = new DatagramPacket(data, length);

// URL Handling (new URL(String) è deprecato da Java 20: si parte da un URI)
URL url = URI.create("http://example.com").toURL();
URLConnection connection = url.openConnection();

// Indirizzi di Rete
InetAddress address = InetAddress.getByName("google.com");
```

## 🌍 Indipendenza dalla Piattaforma: Come Funziona?

### La JVM come Astrazione
```mermaid
graph TB
    A[Codice Java<br>Socket, ServerSocket] --> B[Java Virtual Machine]
    B --> C[Windows Sockets]
    B --> D[macOS BSD Sockets]  
    B --> E[Linux POSIX Sockets]
    B --> F[Altri OS]
    
    style A fill:#e3f2fd
    style B fill:#ffebee
```

### Gestione Automatica delle Differenze di OS

#### Differenze Astratte:
- **Byte order**: `DataOutputStream`/`DataInputStream` e `ByteBuffer` usano per default il *network byte order* (big-endian), indipendentemente dalla CPU
- **Encoding dei caratteri**: le stringhe sono Unicode; la codifica dei byte in rete va però scelta esplicitamente (es. `StandardCharsets.UTF_8`), altrimenti con JDK < 18 dipende dal sistema
- **Gestione errori**: eccezioni Java (`ConnectException`, `SocketTimeoutException`, ...) invece dei codici di errore specifici (`errno`, `WSAGetLastError`)
- **Percorsi dei file**: `java.nio.file.Path` gestisce i separatori del sistema (`/` o `\`); per costruire percorsi portabili usa `Path.of("dir", "file")`

## 🚀 Funzionalità Avanzate Built-in

### 1. Gestione Automatica dei Protocolli
```java
// Il sistema operativo gestisce per Java (e per ogni altro linguaggio):
// - handshake TCP, ritrasmissioni, controllo di flusso e di congestione
// - buffer di invio e ricezione del kernel
// Il programmatore sceglie invece i timeout applicativi:

Socket socket = new Socket();
socket.connect(new InetSocketAddress(host, port), 5000); // Timeout di connessione: 5 s
socket.setSoTimeout(10000);                              // Timeout di ogni lettura: 10 s
```

### 2. Supporto Multithreading Integrato
```java
// Server multithreaded con poche righe di codice
try (ServerSocket server = new ServerSocket(8080)) {
    while (true) {
        Socket client = server.accept();
        new Thread(() -> handleClient(client)).start();
    }
}
```

### 3. Sicurezza delle Comunicazioni
```java
// TLS integrato nel JDK: SSLSocket al posto di Socket
SSLSocketFactory factory = (SSLSocketFactory) SSLSocketFactory.getDefault();
try (SSLSocket socket = (SSLSocket) factory.createSocket("example.com", 443)) {
    socket.startHandshake(); // Verifica il certificato del server e negozia le chiavi
}
```

> ⚠️ Il vecchio `SecurityManager` è deprecato dal JDK 17 e disabilitato in modo
> permanente dal JDK 24 (JEP 486): non va più usato per limitare l'accesso alla rete.
> Oggi si usano firewall, container e permessi del sistema operativo.

### 4. Supporto per Protocolli Applicativi
```java
// HTTP Client integrato (dalle versioni più recenti)
HttpClient client = HttpClient.newHttpClient();
HttpRequest request = HttpRequest.newBuilder()
    .uri(URI.create("https://api.example.com"))
    .build();

HttpResponse<String> response = client.send(request, 
    HttpResponse.BodyHandlers.ofString());
```

## 💡 Esempi di Indipendenza dalla Piattaforma

Lo stesso programma compilato una sola volta funziona su Windows, Linux e macOS:

```java
import java.net.InetAddress;
import java.net.NetworkInterface;

public class InfoRete {
    public static void main(String[] args) throws Exception {
        System.out.println("Sistema: " + System.getProperty("os.name"));
        System.out.println("Host locale: " + InetAddress.getLocalHost());
        // Elenca le interfacce attive: i nomi cambiano (eth0, en0, "Ethernet"),
        // ma il codice è identico su ogni sistema operativo.
        NetworkInterface.networkInterfaces()
                .filter(ni -> { try { return ni.isUp(); } catch (Exception e) { return false; } })
                .forEach(ni -> System.out.println(" - " + ni.getName()));
    }
}
```

Output atteso (esempio su Linux; su Windows i nomi delle interfacce sono diversi):
```text
Sistema: Linux
Host locale: pc-laboratorio/192.168.1.20
 - lo
 - eth0
```

## 🛡️ Vantaggi dell'Approccio Java

### 1. **Zero Dipendenze Esterne**
```java
// Tutto nel JDK - nessun download aggiuntivo
import java.net.*;            // Socket, ServerSocket, DatagramSocket, URL/URI
import java.net.http.*;       // HttpClient (JDK 11+)
import java.nio.channels.*;   // Canali non bloccanti e Selector
import javax.net.ssl.*;       // TLS: SSLSocket, SSLContext
```

### 2. **Manutenibilità e Leggibilità**
```java
// Codice chiaro e auto-documentante
URL url = URI.create("https://api.service.com/data").toURL();
URLConnection conn = url.openConnection();

// vs codice C equivalente molto più verboso
```

### 3. **Gestione Errori Robusta**
```java
try {
    Socket socket = new Socket(host, port);
    // Gestione automatica degli errori di rete
} catch (UnknownHostException e) {
    System.err.println("Host sconosciuto: " + e.getMessage());
} catch (ConnectException e) {
    System.err.println("Connessione rifiutata: " + e.getMessage());
} catch (IOException e) {
    System.err.println("Errore I/O: " + e.getMessage());
}
```

### 4. **Performance Competitive**
```java
// Con NIO, Java compete con le performance del C++
Selector selector = Selector.open();
ServerSocketChannel serverChannel = ServerSocketChannel.open();
serverChannel.configureBlocking(false);
serverChannel.register(selector, SelectionKey.OP_ACCEPT);
```

## 🔧 Best Practices per Networking Java

### 1. Usa Try-with-Resources
```java
// Gestione automatica della chiusura
try (Socket socket = new Socket(host, port);
     OutputStream out = socket.getOutputStream();
     InputStream in = socket.getInputStream()) {
    
    // Lavora con gli stream
    out.write(data);
    
} // Chiusura automatica garantita
```

### 2. Gestisci gli Timeout
```java
Socket socket = new Socket();
socket.setSoTimeout(3000); // Timeout di 3 secondi
socket.connect(new InetSocketAddress(host, port), 5000);
```

### 3. Usa ExecutorService per Connessioni Multiple
```java
ExecutorService threadPool = Executors.newFixedThreadPool(10);
try (ServerSocket server = new ServerSocket(8080)) {
    while (true) {
        Socket client = server.accept();
        threadPool.submit(() -> handleClient(client));
    }
}
```

## 📊 Confronto Pratico: Java vs Altri Linguaggi

### Sviluppo di un Server Echo
**Java (frammento essenziale, un client alla volta):**
```java
try (ServerSocket server = new ServerSocket(8080)) {
    while (true) {
        try (Socket client = server.accept()) {
            // Copia tutto ciò che arriva verso il mittente finché il client non chiude (EOF)
            client.getInputStream().transferTo(client.getOutputStream());
        }
    }
}
```

**C POSIX (40+ righe):**
```c
// Codice verbose con gestione manuale errori
int server_fd = socket(AF_INET, SOCK_STREAM, 0);
// ... bind, listen, accept, read, write, close manuali
```

**Python (simile a Java ma dipendenze interpreter):**
```python
import socket
with socket.socket() as s:
    s.bind(('localhost', 8080))
    s.listen()
    client, addr = s.accept()
    # Gestione manuale dei dati
```

## 🎯 Perché Scegliere Java per il Networking?

### Scenari Ideali per Java:
- ✅ **Applicazioni Enterprise**
- ✅ **Microservizi e Cloud**
- ✅ **Prototipazione Rapida**  
- ✅ **Team con Competenze Eterogenee**
- ✅ **Deploy Multi-Piattaforma**
- ✅ **Manutenibilità a Lungo Termine**

### Quando Considerare Alternative:
- ⚠️ **Embedded Systems con Risorse Limitate**
- ⚠️ **Performance estreme real-time** (le pause del garbage collector vanno considerate)
- ⚠️ **Controllo Hardware Diretto**

## 🔮 Il Futuro: Java nel Moderno Networking

### HTTP/2 Client (Java 11+)
```java
HttpClient client = HttpClient.newBuilder()
    .version(HttpClient.Version.HTTP_2) // Usa HTTP/2 se il server lo supporta, altrimenti HTTP/1.1
    .build();

HttpRequest request = HttpRequest.newBuilder()
    .uri(URI.create("https://www.example.com/"))
    .build();

HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
System.out.println(response.version() + " " + response.statusCode()); // es. HTTP_2 200
```

### WebSocket API (Jakarta EE; lato client anche `java.net.http.WebSocket` dal JDK 11)
```java
@ServerEndpoint("/chat")
public class ChatEndpoint {
    @OnOpen
    public void onOpen(Session session) {
        // Gestione connessioni WebSocket
    }
}
```

## 💎 Conclusioni

Java rimane una scelta eccellente per lo sviluppo di applicazioni di rete grazie a:

1. **🌐 Indipendenza completa dalla piattaforma**
2. **📚 Ricche funzionalità built-in**  
3. **⚡ Performance competitive** con NIO
4. **🛡️ Sicurezza e robustezza** integrate
5. **👥 Vasta community** e ecosystem

```java
// "Write Once, Run Anywhere" applicato al networking
System.out.println("Stesso bytecode, stessa API di rete su ogni sistema operativo");
```

---

## Navigazione del Corso
- [📑 Torna all'Indice del Corso](../README.md)
- [⬅️ Guida Precedente](05-Tipologie-di-Applicazioni.md)
- [➡️ Guida Successiva](../02-Ambiente-Sviluppo/README.md)

---

*Corso "Socket Programming in Java" - ITIS Cannizzaro*  
*Versione 1.0 - Ottobre 2025*