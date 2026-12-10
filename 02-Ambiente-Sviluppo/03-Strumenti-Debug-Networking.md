# 3. Strumenti Debug Networking

## Introduzione
Quando un programma di rete non funziona, il problema può trovarsi in punti molto diversi: il server non è in ascolto, ascolta sull'indirizzo sbagliato, un firewall scarta i pacchetti, i due programmi non usano lo stesso protocollo applicativo, oppure un thread resta bloccato in lettura. Questa guida presenta gli strumenti essenziali e un metodo per restringere la ricerca, dal sistema operativo fino al codice Java.

## Teoria

### Un metodo in quattro passi

```mermaid
flowchart TD
    A[1. Il processo è in ascolto?<br>ss / netstat / Get-NetTCPConnection] --> B[2. La porta è raggiungibile?<br>nc -zv / Test-NetConnection]
    B --> C[3. Cosa viaggia sulla rete?<br>tcpdump / Wireshark]
    C --> D[4. Cosa fa il programma?<br>log, jstack, debugger]
```

Interpretare l'esito della connessione aiuta a scegliere il passo successivo:

| Sintomo lato client | Significato probabile |
|---|---|
| `ConnectException: Connection refused` | L'host ha risposto con un RST: nessun processo ascolta su quella porta e indirizzo |
| `SocketTimeoutException: Connect timed out` | Nessuna risposta: host spento o irraggiungibile, oppure firewall che scarta i pacchetti |
| `UnknownHostException` | Il nome non viene risolto dal DNS (o è scritto male) |
| Connessione riuscita ma nessuna risposta | Problema applicativo: per esempio il client attende una riga e il server non invia il newline o non fa `flush()` |
| `SocketTimeoutException: Read timed out` | La connessione esiste, ma i dati attesi non sono arrivati entro `setSoTimeout` |

### Strumenti essenziali

#### 1. ss / netstat: chi è in ascolto
```bash
ss -tlnp                 # Socket TCP in ascolto con processo (Linux)
ss -tnp state established
netstat -ano             # Windows: tutte le connessioni con PID
```
La guida successiva, [Monitorare i socket dalla CLI](04-Monitorare-i-Socket-dalla-CLI), approfondisce questi comandi.

#### 2. Netcat (nc): un client e un server "universali"
```bash
nc -l 8080               # Server di test (netcat-openbsd)
nc localhost 8080        # Client di test: ciò che scrivi viene inviato come testo
nc -zv localhost 8000-8100   # Verifica quali porte accettano connessioni (solo host autorizzati)
```
Con netcat puoi provare un server a righe di testo prima di scrivere il client Java. Non funziona invece con protocolli binari come `writeUTF`/`readUTF`.

#### 3. tcpdump e Wireshark: cosa passa sulla rete
```bash
sudo tcpdump -i any -nn tcp port 8080           # Mostra i pacchetti in tempo reale
sudo tcpdump -i any -nn -A tcp port 8080        # Con il contenuto in ASCII
sudo tcpdump -i any -w capture.pcap port 8080   # Salva per aprire il file con Wireshark
```
Wireshark (interfaccia grafica) e TShark (riga di comando) sono trattati nella guida [Nmap e TShark](05-Nmap-e-TShark.md).

#### 4. Strumenti del JDK
```bash
jps -l                       # Elenca i processi Java con il loro PID
jstack <PID>                 # Thread dump: mostra dove è fermo ogni thread
jcmd <PID> Thread.print      # Equivalente moderno di jstack
```
Un thread dump è il modo più rapido per capire perché un server "non risponde": se il thread del client è in `SocketInputStream.read` o `NioSocketImpl.read`, sta aspettando dati; se il thread principale è in `accept`, sta aspettando nuove connessioni.

### Debugging delle applicazioni Java

#### Proprietà della JVM utili
```bash
# Dettagli dell'handshake TLS (SSLSocket, HTTPS)
java -Djavax.net.debug=ssl:handshake MioClient

# Log di java.net.http.HttpClient: richieste, header, errori
java -Djdk.httpclient.HttpClient.log=errors,requests,headers MioClient

# Forza IPv4: utile se "localhost" viene risolto prima in ::1 e il server ascolta solo su IPv4
java -Djava.net.preferIPv4Stack=true MioClient

# Debugger remoto: VS Code o IntelliJ si collegano alla porta 5005
java -agentlib:jdwp=transport=dt_socket,server=y,suspend=n,address=*:5005 MioServer
```

> ℹ️ Le classi `Socket` e `ServerSocket` non scrivono log: per sapere cosa accade
> devi aggiungere tu i messaggi nel codice, oppure osservare la rete con gli
> strumenti sopra.

#### Logging nel codice
```java
import java.util.logging.Logger;

public class ServerConLog {
    private static final Logger LOG = Logger.getLogger(ServerConLog.class.getName());

    static void gestisci(java.net.Socket client) {
        // Registra sempre gli endpoint: permettono di collegare il log alle catture di rete
        LOG.info(() -> "Connessione da " + client.getRemoteSocketAddress()
                + " a " + client.getLocalSocketAddress());
    }
}
```

Output tipico di `java.util.logging`:
```text
dic 09, 2026 10:15:00 AM ServerConLog gestisci
INFO: Connessione da /127.0.0.1:52114 a /127.0.0.1:8080
```

## 🔗 Esempi di Riferimento

- [Esempio 01: Network Utils](./esempi/NetworkUtils.java) - Scansione di porte, latenza di connessione, monitoraggio periodico. Possibile output:
  ```text
  ⏱️ Test Latenza: localhost:22
  ========================================
  Tentativo 1: 1 ms
  Tentativo 2: 0 ms

  Risultati: 2/2 successi, latenza media: 0.5 ms
  ```
- [Esempio 02: Test Ambiente](./esempi/TestAmbiente.java) - Verifica JDK, interfacce di rete, DNS e raggiungibilità di Internet.

## 💡 Best Practices, Tips & Tricks

- Procedi **dal basso verso l'alto**: prima verifica che il server sia in ascolto, poi la raggiungibilità, infine il protocollo applicativo.
- Distingui **refused** da **timeout**: sono sintomi di problemi diversi.
- Controlla l'**indirizzo di ascolto**: un server in ascolto su `127.0.0.1` non è raggiungibile dagli altri PC.
- Prova il protocollo con **netcat** prima di scrivere il client.
- Nei log includi sempre **endpoint, thread e orario**.
- Se un server sembra bloccato, fai un **thread dump** prima di riavviarlo.

⚠️ **Errori comuni da evitare**:
- Catturare `Exception` e stampare solo `e.getMessage()`: si perde il tipo dell'errore.
- Dimenticare `flush()` (o il newline) e credere che "la rete non funzioni".
- Eseguire tcpdump o Wireshark su reti non proprie senza autorizzazione.

## 🧠 Verifica dell'Apprendimento

### Domande a Scelta Multipla

1. **Il client riceve `Connection refused`. Qual è la causa più probabile?**  
    a) Un firewall scarta i pacchetti  
    b) Nessun processo è in ascolto su quella porta  
    c) Il DNS non risolve il nome

2. **Quale strumento mostra dove è fermo ciascun thread di un server Java?**  
    a) `jstack` (o `jcmd <PID> Thread.print`)  
    b) `ping`  
    c) `nc -zv`

3. **Quale proprietà mostra i dettagli dell'handshake TLS?**  
    a) `-Djava.net.preferIPv4Stack=true`  
    b) `-Djavax.net.debug=ssl:handshake`  
    c) `-Dcom.sun.net.useExclusiveBind=false`

### Risposte alle Domande
1. **Risposta corretta: b)** L'host ha risposto con un RST; un firewall che scarta i pacchetti provoca invece un timeout, e un errore DNS provoca `UnknownHostException`.
2. **Risposta corretta: a)** Il thread dump mostra lo stack di ogni thread, per esempio un thread fermo in `read` o in `accept`.
3. **Risposta corretta: b)** `javax.net.debug` attiva il log di JSSE; le altre proprietà riguardano lo stack IP e il bind delle porte su Windows.

### Proposte di Esercizi
- *Esercizio 1 (Facile):* Avvia un server di esempio, poi provoca e annota i tre errori `Connection refused`, `UnknownHostException` e `Read timed out`.
- *Esercizio 2 (Intermedio):* Cattura con tcpdump una sessione tra client e server del modulo 03 e individua handshake, dati e chiusura.
- *Esercizio 3 (Avanzato):* Fai bloccare un server su una lettura senza timeout e individua il thread fermo con `jstack`; poi correggi il codice con `setSoTimeout`.

## Navigazione del Corso
- [📑 Torna all'Indice del Corso](../README.md)
- [⬅️ Guida Precedente](02-Classi-Networking-Java.md)
- [➡️ Guida Successiva](04-Monitorare-i-Socket-dalla-CLI)
