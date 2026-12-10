# 11. Broadcast: limitato, diretto, implementazione e sicurezza

## Introduzione
Il broadcast è il modo più semplice di parlare a "tutti": un datagramma inviato all'indirizzo di broadcast viene consegnato a **ogni host della rete locale**, senza che nessuno debba aderire a un gruppo. È il meccanismo con cui un PC appena acceso chiede un indirizzo al server DHCP, quando ancora non conosce nessuno. Proprio questa semplicità lo rende costoso e delicato: ogni host deve elaborare ogni broadcast, i router non lo inoltrano e in passato è stato usato per attacchi di amplificazione.

Questa guida distingue broadcast limitato e diretto, mostra come calcolarli e usarli in Java e Node.js, ne spiega i limiti e lo confronta con il multicast della [guida precedente](10-Socket-Multicast-Java.md).

## Teoria

### Due tipi di broadcast IPv4

| Tipo | Indirizzo | Destinatari | Attraversa i router? |
|---|---|---|---|
| **Limitato** | `255.255.255.255` | Tutti gli host del segmento su cui esce il datagramma | **Mai** |
| **Diretto** (della sottorete) | Indirizzo di rete con tutti i bit host a 1, es. `192.168.1.255` per `192.168.1.0/24` | Tutti gli host di quella sottorete | Per default no ([RFC 2644](https://www.rfc-editor.org/rfc/rfc2644.html)) |

A livello 2 entrambi diventano frame con MAC di destinazione `ff:ff:ff:ff:ff:ff`, che ogni scheda accetta e passa al sistema operativo. Lo switch li inoltra su **tutte le porte della stessa VLAN**: una VLAN coincide con un **dominio di broadcast**.

**Definizioni chiave**
- **Dominio di broadcast**: l'insieme degli host raggiunti da un broadcast; è delimitato dai router (e dalle VLAN).
- **SO_BROADCAST**: opzione del socket che autorizza l'invio a indirizzi di broadcast. Senza, il sistema rifiuta l'invio con un errore di permesso.
- In **IPv6 il broadcast non esiste**: si usa il gruppo multicast `ff02::1` (tutti i nodi del link) o, meglio, gruppi dedicati.

### Calcolare il broadcast diretto

Il broadcast diretto si ottiene dall'indirizzo e dal prefisso, mettendo a 1 i bit host: `broadcast = indirizzo | ~maschera`.

| Indirizzo/prefisso | Maschera | Rete | Broadcast | Host utilizzabili |
|---|---|---|---|---|
| `192.168.1.20/24` | 255.255.255.0 | 192.168.1.0 | **192.168.1.255** | 254 |
| `192.168.10.20/25` | 255.255.255.128 | 192.168.10.0 | **192.168.10.127** | 126 |
| `10.1.2.3/16` | 255.255.0.0 | 10.1.0.0 | **10.1.255.255** | 65534 |
| `172.16.5.9/30` | 255.255.255.252 | 172.16.5.8 | **172.16.5.11** | 2 |
| `10.0.0.1/31` | 255.255.255.254 | 10.0.0.0 | *nessuno* ([RFC 3021](https://www.rfc-editor.org/rfc/rfc3021.html)) | 2 |

> ⚠️ Il broadcast non termina sempre con `.255`: dipende dal prefisso. Ricavalo dalla configurazione reale della scheda (`ip -4 addr` su Linux mostra il campo `brd`; in PowerShell `Get-NetIPAddress` mostra `PrefixLength`).

In Java il sistema operativo fornisce il broadcast già calcolato:

```java
for (NetworkInterface ni : Collections.list(NetworkInterface.getNetworkInterfaces())) {
    for (InterfaceAddress ia : ni.getInterfaceAddresses()) {
        if (ia.getAddress() instanceof Inet4Address) {
            System.out.println(ni.getName() + " " + ia.getAddress().getHostAddress()
                    + "/" + ia.getNetworkPrefixLength() + " broadcast=" + ia.getBroadcast());
        }
    }
}
```

`getBroadcast()` restituisce `null` per IPv6, per i prefissi /31 e /32 e per le interfacce senza broadcast (il loopback, su Linux).

### Limitato o diretto?

Con `255.255.255.255` è il sistema operativo a decidere **da quale scheda** esce il datagramma, di solito quella della route predefinita. Su un PC con più schede il risultato può non essere quello atteso. Il broadcast diretto, invece, segue la route verso quella sottorete e quindi esce dalla scheda giusta. Nei programmi preferisci il **broadcast diretto della scheda scelta**; il limitato resta utile quando l'host non conosce ancora la propria rete, come nel caso di DHCP.

### Implementazione in Java

```mermaid
sequenceDiagram
    participant S as Mittente (DatagramSocket)
    participant SW as Switch (stessa VLAN)
    participant A as Host A (in ascolto su 6100)
    participant B as Host B (nessun programma sulla porta)
    S->>SW: datagramma a 192.168.1.255:6100 (MAC ff:ff:ff:ff:ff:ff)
    SW->>A: copia
    SW->>B: copia
    Note over A: consegnato al socket sulla porta 6100
    Note over B: elaborato dal sistema e scartato (porta chiusa)
```

**Mittente**
```java
try (DatagramSocket socket = new DatagramSocket()) {
    socket.setBroadcast(true);                               // SO_BROADCAST
    byte[] data = "ciao a tutti".getBytes(StandardCharsets.UTF_8);
    InetAddress dest = InetAddress.getByName("192.168.1.255");
    socket.send(new DatagramPacket(data, data.length, dest, 6100));
}
```

In Java `DatagramSocket` ha `SO_BROADCAST` già attivo, ma è buona norma impostarlo esplicitamente. Se lo si disattiva, l'invio fallisce con `BindException: Permission denied`. In **Node.js** invece `setBroadcast(true)` è **obbligatorio** e va chiamato dopo il bind; senza, l'invio fallisce con `EACCES`.

**Ricevitore**
```java
try (DatagramSocket socket = new DatagramSocket(6100)) {     // bind su 0.0.0.0:6100
    byte[] buf = new byte[1025];
    DatagramPacket p = new DatagramPacket(buf, buf.length);
    socket.receive(p);                                       // p.getAddress() = mittente
}
```

- Non esiste un "join": basta ascoltare sulla porta.
- Fai il bind sull'**indirizzo jolly** (`0.0.0.0`, cioè il costruttore con la sola porta). Su Linux un socket associato a un IP unicast specifico non riceve i broadcast.
- Sullo stesso PC può ascoltare **un solo programma per porta** (senza `SO_REUSEADDR` il secondo bind fallisce con `BindException`). Se servono più ricevitori sullo stesso host, usa il multicast.
- Per **rispondere** si usa l'indirizzo del mittente, in unicast: è lo schema "richiesta broadcast, risposta unicast" della [guida 12](12-Discovery-Servizi.md).

### Limitazioni

| Limite | Conseguenza |
|---|---|
| Non attraversa i router | Funziona solo nel segmento locale (stessa VLAN) |
| Ogni host lo elabora | Consuma CPU anche sugli host non interessati; con molti messaggi rallenta tutta la rete |
| Nessun filtro per gruppo | Lo switch non può limitare il traffico alle porte interessate (con il multicast e l'IGMP snooping sì) |
| Wi-Fi | I broadcast sono trasmessi alla velocità minima dell'access point e senza conferme: costano più tempo radio e si perdono più spesso; alcune reti (ospiti, hotspot) isolano i client e li bloccano |
| Firewall | Il firewall di Windows con profilo "Rete pubblica" e molte reti aziendali bloccano i broadcast in ingresso |
| IPv6 | Non esiste: va sostituito con il multicast |
| UDP | Nessuna conferma: inviare con successo non significa che qualcuno abbia ricevuto |

### Sicurezza

- **Attacchi di amplificazione (Smurf).** Un attaccante inviava un ping al broadcast diretto di una rete remota, falsificando come mittente l'indirizzo della vittima: centinaia di host rispondevano alla vittima. Per questo i router non inoltrano più il broadcast diretto (RFC 2644) e molti sistemi non rispondono ai ping in broadcast. Un servizio che risponde a richieste broadcast deve essere progettato in modo da **non amplificare**: risposte brevi, nessuna risposta a richieste non valide, limite di frequenza.
- **Nessuna riservatezza.** Tutti gli host della rete ricevono il datagramma: non inviare mai dati personali o credenziali in broadcast.
- **Nessuna autenticazione.** Chiunque nella rete può inviare un broadcast con contenuto e mittente falsificati. Valida sempre formato e dimensione, e non fidarti dell'indirizzo sorgente.
- **Tempeste di broadcast (broadcast storm).** Un anello di switch senza Spanning Tree, o un programma che risponde in broadcast ai broadcast, può saturare la rete. Invia a **ritmo limitato** e rispondi in unicast.
- **Autorizzazione.** Fai prove di broadcast solo sulla rete del laboratorio e con l'autorizzazione del docente.

### Broadcast o multicast?

| Aspetto | Broadcast | Multicast |
|---|---|---|
| Destinatari | Tutti gli host del segmento | Solo i membri del gruppo |
| Adesione | Nessuna | `joinGroup` (IGMP) |
| Oltre il router | No | Sì, se la rete è configurata |
| Carico sugli altri host | Tutti elaborano il frame | Le schede filtrano per MAC multicast |
| Più ricevitori sullo stesso PC | Solo con `SO_REUSEADDR` | Sì, è il caso normale |
| IPv6 | Non esiste | Sì |
| Quando usarlo | Host che non conosce ancora la rete (DHCP), discovery semplice in una LAN piccola | Distribuzione continua di dati, discovery di servizi, applicazioni in rete aziendale |

### Osservare il traffico

```bash
sudo tcpdump -i eth0 -n -e udp port 6100      # -e mostra anche i MAC: dst ff:ff:ff:ff:ff:ff
```

In Wireshark i filtri utili sono `eth.dst == ff:ff:ff:ff:ff:ff` (tutti i broadcast) e `udp.port == 6100` (solo quelli dell'esempio).

## 🔗 Esempi di Riferimento

- [Esempio 01: BroadcastAddresses](./esempi/11.01-broadcast-java/BroadcastAddresses.java) - Indirizzo, prefisso, rete e broadcast di ogni scheda; calcolo del broadcast di un CIDR. Con `java BroadcastAddresses 192.168.10.20/25 172.16.5.9/30`:
  ```text
  CIDR richiesto       Rete              Broadcast         Host utilizzabili
  192.168.10.20/25     192.168.10.0      192.168.10.127    126
  172.16.5.9/30        172.16.5.8        172.16.5.11       2
  ```
- [Esempio 02: BroadcastSender](./esempi/11.01-broadcast-java/BroadcastSender.java) e [BroadcastReceiver](./esempi/11.01-broadcast-java/BroadcastReceiver.java) - Invio al broadcast limitato, diretto o calcolato da un CIDR, sulla porta 6100. Con `java BroadcastSender 192.168.1.20/24 6100 3` il ricevitore stampa:
  ```text
  PRONTO porta 6100 (tutte le interfacce)
  RICEVUTO da 192.168.1.20:47613: BROADCAST|1|1796849054779
  RICEVUTO da 192.168.1.20:47613: BROADCAST|2|1796849055780
  RICEVUTO da 192.168.1.20:47613: BROADCAST|3|1796849056781
  ```
  Per una prova sul solo PC (Linux) usa la destinazione `127.255.255.255`.
- [Esempio 03: versione Node.js](./esempi/11.02-broadcast-js/) - `broadcast-sender.js` e `broadcast-receiver.js`, interoperabili con Java.

## 💡 Best Practices, Tips & Tricks

- Preferisci il **broadcast diretto** della scheda scelta a `255.255.255.255`.
- Calcola il broadcast **dal prefisso reale** (`InterfaceAddress.getBroadcast()`), non aggiungendo `.255`.
- Invia a **ritmo limitato** (al massimo qualche messaggio al secondo) e con messaggi brevi.
- Rispondi ai broadcast **in unicast**, mai con un altro broadcast.
- Valida ogni messaggio ricevuto: formato, dimensione, campi.
- Se servono più ricevitori sullo stesso PC, o il traffico deve attraversare router, usa il **multicast**.

⚠️ **Errori comuni da evitare**:
- Dimenticare `setBroadcast(true)` in Node.js (errore `EACCES`).
- Fare il bind del ricevitore su un IP specifico invece che su `0.0.0.0`.
- Aspettarsi che il broadcast raggiunga un'altra sottorete o un PC collegato in VPN.
- Concludere che "non c'è nessuno" perché nessuno ha risposto: firewall e Wi-Fi possono bloccare i broadcast.

## 🧠 Verifica dell'Apprendimento

### Domande a Scelta Multipla

1. **Qual è il broadcast diretto della sottorete di `10.20.30.40/22`?**  
    a) `10.20.30.255`  
    b) `10.20.31.255`  
    c) `10.20.255.255`

2. **Perché i router non inoltrano il broadcast diretto verso altre reti?**  
    a) Perché IPv4 non lo prevede  
    b) Per evitare attacchi di amplificazione come Smurf (RFC 2644)  
    c) Perché il TTL dei broadcast è sempre 0

3. **Che cosa succede in Node.js se si invia a `192.168.1.255` senza `setBroadcast(true)`?**  
    a) Il datagramma viene inviato in unicast al primo host  
    b) L'invio fallisce con `EACCES`  
    c) Il datagramma viene convertito in multicast

### Risposte alle Domande
1. **Risposta corretta: b)** Con /22 i bit host sono gli ultimi 10: la rete è `10.20.28.0` e il broadcast `10.20.31.255`.
2. **Risposta corretta: b)** Un singolo pacchetto verso il broadcast di una rete remota farebbe rispondere tutti gli host, moltiplicando il traffico verso la vittima.
3. **Risposta corretta: b)** Il sistema rifiuta l'invio se il socket non ha l'opzione `SO_BROADCAST`; in Java è già attiva per impostazione predefinita.

### Proposte di Esercizi
- *Esercizio 1 (Facile):* Esegui `java BroadcastAddresses` sul tuo PC e confronta il risultato con `ip -4 addr` o `Get-NetIPAddress`. Calcola a mano il broadcast di tre CIDR e verificalo con il programma.
- *Esercizio 2 (Intermedio):* Con un ricevitore su due PC della stessa rete, invia prima a `255.255.255.255` e poi al broadcast diretto. Cattura con tcpdump o Wireshark e verifica MAC di destinazione, IP di destinazione e scheda di uscita.
- *Esercizio 3 (Avanzato):* Realizza un "chi c'è?": il client invia `PING|id` in broadcast e i server rispondono in unicast `PONG|id|nome`. Il server deve ignorare le richieste malformate e rispondere al massimo una volta al secondo allo stesso mittente (protezione dall'amplificazione).

## Navigazione del Corso
- [📑 Torna all'Indice del Corso](../README.md)
- [⬅️ Guida Precedente](10-Socket-Multicast-Java.md)
- [➡️ Guida Successiva](12-Discovery-Servizi.md)
