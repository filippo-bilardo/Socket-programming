# 10. Socket multicast in Java

## Introduzione
Nella [guida precedente](09-Concetti-Multicast.md) hai visto che cosa sono i gruppi multicast e come la rete li gestisce. Ora passi al codice. In Java un ricevitore multicast è un socket UDP che, oltre al bind su una porta, **aderisce a un gruppo su una specifica interfaccia di rete**. Il mittente invia al gruppo come farebbe verso un host qualunque, scegliendo però l'interfaccia di uscita e il TTL.

Le classi sono poche (`MulticastSocket`, oppure `DatagramChannel` con `MembershipKey`), ma i dettagli contano: quale interfaccia, quale porta, chi riceve le proprie copie, come uscire dal gruppo. Questa guida li affronta uno per uno, con esempi Java e Node.js interoperabili.

## Teoria

### Flusso di lavoro

```mermaid
sequenceDiagram
    participant S as Mittente (MulticastSocket, porta effimera)
    participant N as Rete locale
    participant R1 as Ricevitore 1
    participant R2 as Ricevitore 2
    R1->>R1: bind(6000) + joinGroup(239.255.0.1, eth0)
    R2->>R2: bind(6000) + joinGroup(239.255.0.1, eth0)
    Note over R1,R2: il sistema operativo invia gli IGMP Report
    S->>S: setNetworkInterface(eth0), setTimeToLive(1)
    S->>N: send(datagramma → 239.255.0.1:6000)
    N->>R1: copia
    N->>R2: copia
    R1->>R1: leaveGroup + close
```

**Ricevitore**
1. Crea il socket e abilita `SO_REUSEADDR` **prima del bind**, se più programmi sullo stesso PC devono usare la stessa porta.
2. Fai il **bind sulla porta** del gruppo, sull'indirizzo jolly `0.0.0.0`.
3. **Aderisci al gruppo** indicando gruppo, porta e interfaccia: `joinGroup(new InetSocketAddress(gruppo, porta), interfaccia)`.
4. Ricevi in un ciclo con `receive()`, come in UDP unicast.
5. **Lascia il gruppo** con `leaveGroup(...)` e chiudi il socket.

**Mittente**
1. Crea un socket (porta effimera).
2. Scegli l'**interfaccia di uscita** e il **TTL**.
3. Invia un `DatagramPacket` con destinazione `gruppo:porta`. **Non serve il join.**

### La classe MulticastSocket

`MulticastSocket` estende `DatagramSocket` aggiungendo le operazioni sui gruppi.

| Metodo / opzione | Significato |
|---|---|
| `new MulticastSocket()` / `new MulticastSocket(porta)` | Socket con `SO_REUSEADDR` già attivo e bind sulla porta (effimera se omessa) |
| `new MulticastSocket(null)` | Socket non ancora associato: permette di impostare opzioni prima di `bind()` |
| `joinGroup(SocketAddress gruppo, NetworkInterface ni)` | Adesione al gruppo sull'interfaccia indicata |
| `leaveGroup(SocketAddress gruppo, NetworkInterface ni)` | Uscita dal gruppo |
| `setTimeToLive(int)` / `IP_MULTICAST_TTL` | Numero massimo di router attraversati (predefinito **1**) |
| `setNetworkInterface(ni)` / `IP_MULTICAST_IF` | Interfaccia da cui partono i datagrammi multicast inviati |
| `setOption(IP_MULTICAST_LOOP, true)` | Consegna una copia dei propri invii anche ai ricevitori dello stesso host (predefinito attivo) |

> ⚠️ **API deprecate.** `joinGroup(InetAddress)` e `leaveGroup(InetAddress)` sono deprecate dal JDK 14: lasciano al sistema la scelta dell'interfaccia. Sono deprecati anche `setInterface()`, `setTTL()` e `setLoopbackMode()`. Quest'ultimo ha una semantica invertita: `true` significa "disabilita il loopback", ed era una fonte frequente di errori. Usa le forme con `NetworkInterface` e `StandardSocketOptions`.

Dal JDK 17 anche `DatagramSocket` offre `joinGroup(SocketAddress, NetworkInterface)` e `leaveGroup(...)`; `MulticastSocket` resta la scelta più leggibile e quella usata negli esempi.

### Perché l'interfaccia è così importante

Un PC moderno ha spesso molte interfacce: Ethernet, Wi-Fi, VPN, adattatori di macchine virtuali e di Docker. Il join avviene **su una scheda**: se il sistema sceglie quella sbagliata, il programma non riceve nulla e non segnala alcun errore. Lo stesso vale per l'invio: un datagramma che esce dall'adattatore della VPN non raggiunge la LAN.

Gli esempi usano la classe di utilità [`MulticastSupport`](./esempi/10.01-multicast-java/MulticastSupport.java), che sceglie l'interfaccia in quest'ordine:
1. la variabile d'ambiente `MULTICAST_IFACE`, che contiene l'**IPv4 della scheda** (non il gruppo);
2. la scheda della **route predefinita**, scoperta con un `DatagramSocket` "connesso" verso un indirizzo di documentazione. Su UDP `connect()` non invia pacchetti: chiede solo al sistema quale IP locale userebbe;
3. la prima scheda attiva, non loopback, **non punto-punto** (le VPN di solito lo sono), con IPv4 e multicast.

Per impostare la variabile:

```bash
# Linux / macOS: individua l'IPv4 della scheda con "ip -4 addr" o "ifconfig"
export MULTICAST_IFACE=192.168.1.20
# Prove sul solo PC, attraverso il loopback
export MULTICAST_IFACE=127.0.0.1
```

```powershell
# Windows PowerShell: individua l'IPv4 con Get-NetIPAddress -AddressFamily IPv4
$env:MULTICAST_IFACE = "192.168.1.20"
```

Imposta la stessa variabile in **tutti i terminali** della prova. Su Windows, al primo avvio il firewall chiede se consentire a Java l'accesso alla rete: per le prove in laboratorio consenti l'accesso alle reti private.

### Il ricevitore passo per passo

```java
NetworkInterface ni = MulticastSupport.networkInterface();
InetAddress group = InetAddress.getByName("239.255.0.1");
InetSocketAddress groupAddress = new InetSocketAddress(group, 6000);

try (MulticastSocket socket = new MulticastSocket(null)) {   // non ancora associato
    socket.setReuseAddress(true);                  // più ricevitori sullo stesso PC
    socket.bind(new InetSocketAddress(6000));      // 0.0.0.0:6000
    socket.joinGroup(groupAddress, ni);            // IGMP Report sulla scheda ni
    try {
        byte[] buf = new byte[1025];
        DatagramPacket p = new DatagramPacket(buf, buf.length);
        while (true) {
            p.setLength(buf.length);               // ripristina la capacità
            socket.receive(p);                     // p.getAddress() = mittente (unicast)
            String text = new String(buf, 0, p.getLength(), StandardCharsets.UTF_8);
            System.out.println(p.getAddress().getHostAddress() + ": " + text);
        }
    } finally {
        socket.leaveGroup(groupAddress, ni);       // stessa coppia gruppo/interfaccia
    }
}
```

Alcuni dettagli importanti:
- **Il mittente visto dal ricevitore** è l'indirizzo unicast della sorgente: si può rispondergli in unicast (è lo schema del discovery, guida 12).
- **Porta e gruppo vanno d'accordo.** Su Linux un socket associato a `0.0.0.0:6000` riceve i datagrammi di **tutti** i gruppi su quella porta a cui *qualunque* socket dell'host ha aderito. Per servizi diversi usa porte diverse, non solo gruppi diversi.
- **Uscita implicita.** Se il programma termina senza `leaveGroup`, il sistema esce comunque dal gruppo alla chiusura del socket.

### Il mittente e il TTL

```java
try (MulticastSocket socket = new MulticastSocket()) {
    socket.setNetworkInterface(ni);                // scheda di uscita
    socket.setTimeToLive(1);                       // solo la rete locale
    socket.setOption(StandardSocketOptions.IP_MULTICAST_LOOP, true);
    byte[] data = "ciao gruppo".getBytes(StandardCharsets.UTF_8);
    socket.send(new DatagramPacket(data, data.length, group, 6000));
}
```

Con `IP_MULTICAST_LOOP` attivo, i ricevitori sullo stesso PC ricevono gli invii locali: è ciò che permette di provare tutto con un solo computer. In un'applicazione come una chat, ogni istanza riceve anche i propri messaggi e deve riconoscerli, per esempio con un identificativo dell'istanza nel messaggio.

### Multicast con NIO: DatagramChannel e MembershipKey

Il package `java.nio.channels` offre un'alternativa usata nei server non bloccanti (con `Selector`), e permette il **filtro sulla sorgente** di IGMPv3:

```java
DatagramChannel ch = DatagramChannel.open(StandardProtocolFamily.INET)
        .setOption(StandardSocketOptions.SO_REUSEADDR, true)
        .bind(new InetSocketAddress(6000))
        .setOption(StandardSocketOptions.IP_MULTICAST_IF, ni);

MembershipKey any  = ch.join(group, ni);           // tutte le sorgenti (ASM)
// oppure
MembershipKey ssm  = ch.join(group, ni, source);   // solo dalla sorgente indicata (SSM)

any.block(spammer);                                // esclude una sorgente (modalità EXCLUDE)
any.drop();                                        // equivale a leaveGroup
```

La `MembershipKey` rappresenta un'adesione: si può interrogare (`isValid()`, `group()`, `sourceAddress()`) e annullare con `drop()`.

### Confronto con Node.js

| Operazione | Java | Node.js (`node:dgram`) |
|---|---|---|
| Più ricevitori sulla stessa porta | `setReuseAddress(true)` prima del bind | `createSocket({type: 'udp4', reuseAddr: true})` |
| Join | `joinGroup(new InetSocketAddress(g, p), ni)` | `addMembership(g, ipScheda)` dopo il bind |
| Leave | `leaveGroup(...)` | `dropMembership(g, ipScheda)` |
| Interfaccia di uscita | `setNetworkInterface(ni)` | `setMulticastInterface(ipScheda)` |
| TTL | `setTimeToLive(ttl)` | `setMulticastTTL(ttl)` |
| Loopback | `setOption(IP_MULTICAST_LOOP, true)` | `setMulticastLoopback(true)` |

In Node.js l'interfaccia si indica con il suo **indirizzo IPv4**, in Java con un oggetto `NetworkInterface`. Le opzioni multicast vanno impostate dopo il bind (evento `listening`).

### Eccezioni e problemi tipici

| Sintomo | Causa probabile |
|---|---|
| `IOException: Network interface not configured for IPv4` (o altra `SocketException`) al join | Interfaccia senza indirizzo IPv4, spenta o non adatta al multicast |
| Nessun errore, ma il ricevitore non riceve | Join sulla scheda sbagliata, porta o gruppo diversi dal mittente, firewall, Wi-Fi con isolamento dei client |
| Funziona sullo stesso PC ma non fra due PC | Interfaccia sbagliata (spesso la VPN), firewall in ingresso, switch con IGMP snooping senza querier |
| Il primo ricevitore funziona, il secondo dà `BindException` | `SO_REUSEADDR` impostato dopo il bind, o non impostato |
| Il ricevitore riceve messaggi di un altro gruppo | Stessa porta usata da gruppi diversi sullo stesso host |

## 🔗 Esempi di Riferimento

- [Esempio 01: MulticastSupport](./esempi/10.01-multicast-java/MulticastSupport.java) - Validazione del gruppo, scelta dell'interfaccia e creazione del ricevitore; usata dagli altri esempi.
- [Esempio 02: MulticastSender](./esempi/10.01-multicast-java/MulticastSender.java) e [MulticastReceiver](./esempi/10.01-multicast-java/MulticastReceiver.java) - Un mittente e più ricevitori su `239.255.0.1:6000`. Con due ricevitori avviati e `java MulticastSender 239.255.0.1 6000 3`, ogni ricevitore stampa:
  ```text
  PRONTO gruppo 239.255.0.1:6000 interfaccia=eth0 (192.168.1.20)
  RICEVUTO da 192.168.1.20:51562 (25 byte): MULTICAST|1|1796849059486
  RICEVUTO da 192.168.1.20:51562 (25 byte): MULTICAST|2|1796849060487
  RICEVUTO da 192.168.1.20:51562 (25 byte): MULTICAST|3|1796849061488
  ```
- [Esempio 03: MulticastChannelReceiver](./esempi/10.01-multicast-java/MulticastChannelReceiver.java) - Ricevitore NIO con `MembershipKey` e join source-specific: indicando una sorgente diversa da quella del mittente non arriva nulla.
- [Esempio 04: versione Node.js](./esempi/10.02-multicast-js/) - `multicast-sender.js` e `multicast-receiver.js`, interoperabili con le classi Java.
- [Esercizio a](./esercizi/a-UDPMulticast/README.md) e [Esercizio b: chat multicast](./esercizi/b-ChatMulticast/README.md).

## 💡 Best Practices, Tips & Tricks

- Usa sempre le forme di `joinGroup`/`leaveGroup` **con `NetworkInterface`**.
- Imposta `SO_REUSEADDR` **prima del bind** quando più ricevitori condividono la porta.
- Usa **porte diverse** per servizi diversi, non solo gruppi diversi.
- Limita la dimensione dei messaggi (es. 1024 byte) e ripristina `setLength()` prima di ogni `receive`.
- Includi nel messaggio un **identificativo dell'istanza** e un **numero di sequenza**: servono a filtrare i propri messaggi e a rilevare perdite e duplicati.
- Lascia il gruppo e chiudi il socket in un `finally` o con try-with-resources.
- Documenta in ogni prova **gruppo, porta, interfaccia e TTL**: sono i quattro parametri da controllare per primi quando "non arriva nulla".

⚠️ **Errori comuni da evitare**:
- Usare `setLoopbackMode(true)` pensando di attivare il loopback (lo disattiva).
- Impostare `MULTICAST_IFACE` al gruppo (`239.255.0.1`) invece che all'IP della scheda.
- Considerare una prova sul solo PC (loopback) come prova di funzionamento sulla LAN.
- Fare join nel mittente "per sicurezza": per inviare a un gruppo non serve aderirvi.

## 🧠 Verifica dell'Apprendimento

### Domande a Scelta Multipla

1. **Quale chiamata è corretta per aderire al gruppo `239.255.0.1` sulla porta 6000 e sulla scheda `ni`?**  
    a) `socket.joinGroup(InetAddress.getByName("239.255.0.1"))`  
    b) `socket.joinGroup(new InetSocketAddress("239.255.0.1", 6000), ni)`  
    c) `socket.connect(new InetSocketAddress("239.255.0.1", 6000))`

2. **Qual è il TTL predefinito di un `MulticastSocket`?**  
    a) 1: il traffico resta sulla rete locale  
    b) 64, come per l'unicast  
    c) 255

3. **Due ricevitori sullo stesso PC devono ascoltare la porta 6000. Che cosa serve?**  
    a) Due gruppi diversi  
    b) `SO_REUSEADDR` attivo prima del bind su entrambi i socket  
    c) Un TTL maggiore di 1

### Risposte alle Domande
1. **Risposta corretta: b)** La forma con `SocketAddress` e `NetworkInterface` fissa la scheda; quella con il solo `InetAddress` è deprecata dal JDK 14, e `connect` non fa alcun join.
2. **Risposta corretta: a)** Per inoltrare oltre un router occorre alzarlo esplicitamente con `setTimeToLive()`.
3. **Risposta corretta: b)** `MulticastSocket(porta)` lo attiva già; se crei il socket con `new MulticastSocket(null)` devi chiamare `setReuseAddress(true)` prima di `bind()`.

### Proposte di Esercizi
- *Esercizio 1 (Facile):* Avvia due `MulticastReceiver` e un `MulticastSender` sullo stesso PC (`MULTICAST_IFACE=127.0.0.1`), poi ripeti con il mittente Node.js. Verifica con `ip maddr show` (o `netsh interface ipv4 show joins`) il gruppo durante la prova.
- *Esercizio 2 (Intermedio):* Modifica `MulticastSender` perché legga le righe da tastiera e le invii al gruppo; aggiungi al messaggio il nome del PC e un numero di sequenza, e fai stampare al ricevitore i numeri mancanti.
- *Esercizio 3 (Avanzato):* Con `MulticastChannelReceiver` e un `Selector`, ascolta **due gruppi su due porte** nello stesso thread e stampa per ogni messaggio da quale gruppo proviene. Poi blocca una sorgente con `MembershipKey.block()`.

## Navigazione del Corso
- [📑 Torna all'Indice del Corso](../README.md)
- [⬅️ Guida Precedente](09-Concetti-Multicast.md)
- [➡️ Guida Successiva](11-Broadcast-Networking.md)
