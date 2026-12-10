# 2. Server TCP multithread

## Introduzione
Nella comunicazione socket tradizionale, un server gestisce un client per volta bloccando l'esecuzione durante l'I/O. Il multithreading consente di gestire **molteplici client contemporaneamente**, consentendo al listener di accettare nuove connessioni mentre i gestori attendono dati. La concorrenza non garantisce un aumento delle prestazioni: thread e connessioni richiedono risorse.

## Teoria

### Capitolo 1: Fondamenti del Multithreading nei Socket

#### 1.1 Il Problema del Modello Single-Thread

Il server tradizionale con un unico thread:

```java
ServerSocket serverSocket = new ServerSocket(5000);
while (true) {
    Socket clientSocket = serverSocket.accept(); // Blocca qui
    // Elabora il client
    // Durante questo tempo, altri client rimangono in coda
}
```

**Limitazioni:**
- Un solo client alla volta
- Se l'elaborazione è lenta, gli altri client attendono
- Inefficiente per server con molte connessioni

#### 1.2 La Soluzione Multithreading

Creare un nuovo thread per ogni client connesso:

```java
ServerSocket serverSocket = new ServerSocket(5000);
while (true) {
    Socket clientSocket = serverSocket.accept();
    // Crea un nuovo thread per gestire il client
    new Thread(new ClientHandler(clientSocket)).start();
}
```

**Vantaggi:**
- Gestione contemporanea di più client
- Server rimane responsivo
- Ogni gestore ha il proprio stack; gli oggetti condivisi restano nella stessa memoria del processo

---

### Capitolo 2: Implementazione di Base

#### 2.1 La Classe ClientHandler

La classe `ClientHandler` implementa `Runnable` e gestisce un singolo client. Salvala in `ClientHandler.java`, con gli import riportati sotto. Salva poi il server in `MultiThreadedServer.java` nella stessa cartella. I primi due blocchi della guida sono invece frammenti illustrativi da inserire in un metodo.

Il protocollo è a righe UTF-8: il client invia una riga terminata da newline, il server risponde con `Echo: ` e il testo ricevuto. La sessione resta aperta fino a EOF o timeout di lettura. Non inviare una richiesta HTTP a questo echo aspettandoti una pagina web.

`socket` e `clientID` non cambiano dopo la costruzione. Il contatore atomico assegna identificativi distinti anche se in futuro i gestori vengono costruiti da più thread; non misura i client attivi. Nell'accept loop di questa guida sarebbe sufficiente un contatore confinato al listener.

```java
import java.io.*;
import java.net.*;
import java.util.concurrent.atomic.AtomicInteger;

/** Un gestore per connessione: il try chiude sempre il socket di sua proprietà. */
public class ClientHandler implements Runnable {
    private final Socket socket;
    private static final AtomicInteger clientCounter = new AtomicInteger();
    private final int clientID;

    public ClientHandler(Socket socket) {
        this.socket = socket;
        this.clientID = clientCounter.incrementAndGet();
    }

    @Override
    public void run() {
        try (Socket owned = socket) {
            socket.setSoTimeout(30000);
            System.out.println("Client #" + clientID + " connesso da " + 
                socket.getInetAddress().getHostAddress());

            // Stream di input/output
            BufferedReader in = new BufferedReader(
                new InputStreamReader(socket.getInputStream(), java.nio.charset.StandardCharsets.UTF_8));
            PrintWriter out = new PrintWriter(
                socket.getOutputStream(), true, java.nio.charset.StandardCharsets.UTF_8);

            String request;
            while ((request = in.readLine()) != null) {
                System.out.println("Client #" + clientID + " ricevuto: " + request);
                
                String response = processRequest(request);
                out.println(response); // println con autoflush rende disponibile la risposta.
                if (out.checkError()) break; // PrintWriter conserva gli errori di scrittura.
            }

            System.out.println("Client #" + clientID + " disconnesso");

        } catch (IOException e) {
            System.err.println("Errore client #" + clientID + ": " + e.getMessage());
        }
    }

    private String processRequest(String request) {
        // Logica di elaborazione
        return "Echo: " + request;
    }
}
```

#### 2.2 Il Server Multithreaded

```java
import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;

/** Solo il listener chiama accept(); ogni gestore diventa proprietario del proprio socket. */
public class MultiThreadedServer {
    private static final int PORT = 5000;

    public void runServer() throws IOException {
        try (ServerSocket listener = new ServerSocket(PORT)) {
            System.out.println("Server avviato sulla porta " + PORT);
            while (true) {
                Socket socket = listener.accept();
                // start() avvia il lavoro altrove; chiamare run() lo renderebbe sequenziale.
                new Thread(new ClientHandler(socket)).start();
            }
        } // Un errore del listener termina il ciclo: non ripetere all'infinito un accept fallito.
    }

    public static void main(String[] args) throws IOException {
        new MultiThreadedServer().runServer();
    }
}
```

---

### Compilazione e prova con due client

```sh
javac -encoding UTF-8 ClientHandler.java MultiThreadedServer.java
java MultiThreadedServer
```

Apri due terminali con un client TCP a righe. Puoi adattare il [client Runnable](esempi/es02-Runnable/TcpClient.java) alla porta 5000; su Linux con netcat installato puoi usare `nc localhost 5000`. Lascia il primo client connesso senza inviare: il secondo deve ricevere ugualmente l'echo. Poi prova caratteri accentati, più righe nella stessa scrittura ed EOF. `readLine()` attende newline o EOF, non la fine di un pacchetto TCP.

Il timeout di 30 secondi riguarda le letture del singolo socket. `PrintWriter` usa UTF-8 e autoflush con `println`; per scritture con `print` occorre un `flush()` esplicito. Un solo gestore legge ciascun input. Il registro di utenti di una chat richiederà invece [sincronizzazione](03-Sincronizzazione-Risorse-Condivise.md).

Questo server introduttivo crea thread senza un limite globale. Ctrl+C termina il processo; per coordinare esplicitamente chiusura del listener, socket attivi e task in coda passa alla [gestione avanzata](04-Multithreading-Avanzato.md). L'ID di un thread o il suo nome aiutano nei log, ma non dimostrano da soli che due gestori siano avanzati contemporaneamente.

---

## 🔗 Esempi di Riferimento

- [Esempio 01: Thread per client con Runnable](esempi/es02-Runnable/TcpServer.java) - Server a righe UTF-8 sulla porta 8080, un `ClientHandler` per connessione.
- [Esempio 02: Echo multithread](esempi/es04-EchoServerMultithread/README.md) - Le varianti Thread, Runnable e lambda sulla porta 5000.
- [Esempio 03: ConnectionPoolServer](esempi/ConnectionPoolServer.java) - Lo stesso schema con un `ExecutorService` a dimensione fissa.
- [Esercizio a: server multithread di base](esercizi/a-Mutithread-base/README.md) - Traccia guidata.

## 💡 Best Practices, Tips & Tricks

- Il thread principale fa **solo** `accept()` e consegna subito il socket a un gestore.
- Ogni gestore **possiede** il proprio socket e lo chiude con try-with-resources, anche in caso di errore.
- Imposta `setSoTimeout` sui socket accettati, così un client inattivo non occupa un thread per sempre.
- Usa un **pool limitato** (`ExecutorService`) quando i client possono essere molti.
- Prova sempre con **almeno due client contemporanei**, EOF, errori e arresto del servizio.

⚠️ **Errori comuni da evitare**:
- Gestire il client nel thread di `accept()`: il server torna sequenziale.
- Condividere stream o socket fra gestori senza un protocollo di accesso.
- Creare thread senza limite: ogni thread consuma memoria e risorse del sistema.

## 🧠 Verifica dell'Apprendimento

### Domande a Scelta Multipla

1. **Quale affermazione sul multithreading nei server socket è corretta?**  
    a) Un nuovo thread per ogni client aumenta sempre le prestazioni  
    b) Il multithreading consente di gestire più client nello stesso intervallo di tempo  
    c) `ExecutorService` è obbligatorio per usare i thread

2. **Quando serve la sincronizzazione in un server multithread?**  
    a) Sempre, per ogni operazione su socket  
    b) Quando più thread accedono a uno stato condiviso e almeno uno lo modifica  
    c) Mai, perché i thread sono isolati

3. **Che cosa accade se un'eccezione non viene catturata nel metodo `run()` di un gestore?**  
    a) Il server si arresta completamente  
    b) L'eccezione arriva al thread principale  
    c) Il thread del gestore termina, ma il server continua

### Risposte alle Domande
1. **Risposta corretta: b)** I client avanzano in modo concorrente; il parallelismo effettivo dipende dai core disponibili. Troppi thread degradano le prestazioni, e si può usare anche `new Thread()` direttamente.
2. **Risposta corretta: b)** Per esempio contatori, liste di utenti o file. In questo esempio ogni socket e i suoi stream appartengono a un solo gestore; se più thread inviano sullo stesso stream, occorre proteggere l'intero messaggio, non solo le singole scritture.
3. **Risposta corretta: c)** Il thread termina e gli altri continuano; per registrare le eccezioni non catturate si usa `setUncaughtExceptionHandler()`. Il socket va comunque chiuso: per questo si usa try-with-resources.

### Proposte di Esercizi
- *Esercizio 1 (Facile): Server echo multithread di base.* Il server accetta più connessioni simultanee, rimanda al client ogni messaggio, visualizza l'indirizzo IP di ogni client e gestisce correttamente la disconnessione.
- *Esercizio 2 (Intermedio): Server calcolatrice.* Il server riceve operazioni come `ADD 5 3`, le esegue nel gestore del client e rimanda il risultato; usa un thread pool con al massimo 5 thread e un timeout sui socket.
- *Esercizio 3 (Avanzato):* Aggiungi al server calcolatrice un comando `STATS` che restituisce il numero di client connessi e di operazioni eseguite, proteggendo correttamente i contatori condivisi.

## Navigazione del Corso
- [📑 Torna all'Indice del Corso](../README.md)
- [⬅️ Guida Precedente](01-Multithreading-Java.md)
- [➡️ Guida Successiva](03-Sincronizzazione-Risorse-Condivise.md)
