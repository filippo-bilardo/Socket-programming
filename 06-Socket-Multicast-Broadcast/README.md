# Esercitazione 06: Socket Multicast e Broadcast

Comunicazione **uno a molti** su UDP: gruppi multicast, broadcast nella rete locale, scelta dell'interfaccia di rete e discovery di servizi. Il modulo parte dai concetti di rete (indirizzi, IGMP, routing) e arriva ad applicazioni complete, come una chat senza server e un sistema di sensori.

**Prerequisiti:** [modulo 05 — Socket UDP](../05-Socket-UDP/README.md) (`DatagramSocket`, `DatagramPacket`, timeout, limiti dei datagrammi), indirizzi IPv4 e prefissi CIDR, nozioni di thread ([modulo 04](../04-Multithread/README.md)) per gli esercizi b e d.

## 🎯 Obiettivi di Apprendimento
- Distinguere unicast, broadcast, multicast e anycast e scegliere il modello adatto a un problema.
- Riconoscere gli intervalli degli indirizzi multicast IPv4/IPv6 e scegliere un gruppo adatto agli esperimenti.
- Spiegare il ruolo di IGMP, dell'IGMP snooping e del routing multicast (PIM), e i limiti di TTL e ambito.
- Usare `MulticastSocket` (join, leave, TTL, interfaccia, loopback) e `DatagramChannel` con `MembershipKey`.
- Calcolare broadcast limitato e diretto, inviare e ricevere broadcast in Java e Node.js, conoscerne limiti e rischi.
- Progettare un discovery di servizi (richiesta/risposta e annunci con scadenza) e riconoscerne i limiti di sicurezza.

## 📚 Guide Teoriche
1. [09 — Concetti di multicast: indirizzi, gruppi, IGMP e routing](09-Concetti-Multicast.md)
2. [10 — Socket multicast in Java](10-Socket-Multicast-Java.md)
3. [11 — Broadcast: limitato, diretto, implementazione e sicurezza](11-Broadcast-Networking.md)
4. [12 — Discovery di servizi su UDP](12-Discovery-Servizi.md)

La numerazione prosegue quella del modulo 05 (guide 06–08).

## 💻 Esempi Pratici
Tutti gli esempi sono nella cartella [`esempi`](./esempi/README.md), con i comandi di compilazione e avvio. Ogni esempio è linkato dalla guida di riferimento.

| Cartella | Guida | Contenuto |
|---|---|---|
| [09.01-indirizzi-multicast](esempi/09.01-indirizzi-multicast/IndirizziMulticast.java) | 09 | Classificazione di indirizzi, MAC multicast, interfacce |
| [10.01-multicast-java](esempi/10.01-multicast-java/) | 10 | `MulticastSender`, `MulticastReceiver`, `MulticastChannelReceiver` (NIO, SSM) |
| [10.02-multicast-js](esempi/10.02-multicast-js/) | 10 | Mittente e ricevitore Node.js interoperabili |
| [11.01-broadcast-java](esempi/11.01-broadcast-java/) | 11 | `BroadcastAddresses`, `BroadcastSender`, `BroadcastReceiver` |
| [11.02-broadcast-js](esempi/11.02-broadcast-js/) | 11 | Mittente e ricevitore Node.js |
| [12.01-discovery](esempi/12.01-discovery/) | 12 | `NetworkDiscoveryBroadcast`, `ServiceDiscoveryMulticast` |

## 🏋️ Esercizi
Le tracce sono nella cartella [`esercizi`](./esercizi/README.md):

| Esercizio | Argomento | Materiale fornito |
|---|---|---|
| [a — Un mittente, più ricevitori](esercizi/a-UDPMulticast/README.md) | Join, interfaccia, byte UTF-8 | Soluzione di riferimento |
| [b — Chat multicast](esercizi/b-ChatMulticast/README.md) ([versione Node.js](esercizi/b-ChatMulticast/README_nodejs.md)) | Ricezione concorrente, identità, uscita locale | Scheletri con TODO, interoperabili |
| [c — Discovery broadcast](esercizi/c-DiscoveryBroadcast/README.md) | Correlazione, scadenza, risposte unicast | Traccia ed esempio completo da confrontare |
| [d — Sensori multicast](esercizi/d-SensoriMulticast/README.md) | Numeri di sequenza, perdite, duplicati, riavvii | Publisher completo, Subscriber da scrivere |

## ⚙️ Preparazione del laboratorio

- **Software:** JDK 11 o successivo (consigliato 21), nessuna libreria esterna. Node.js è facoltativo, per le prove incrociate.
- **Compilazione:** dalla cartella del singolo esempio, `javac -encoding UTF-8 *.java`. Più cartelle contengono una copia identica di `MulticastSupport.java`: compila sempre una cartella alla volta.
- **Interfaccia di rete:** su PC con più schede (Wi-Fi, VPN, virtualizzazione) imposta `MULTICAST_IFACE` all'**IPv4 della scheda** da usare, in tutti i terminali della prova. Per le prove sul solo PC usa `127.0.0.1`.
  ```bash
  export MULTICAST_IFACE=192.168.1.20        # Linux/macOS
  ```
  ```powershell
  $env:MULTICAST_IFACE = "192.168.1.20"      # Windows PowerShell
  ```
- **Firewall:** su Windows consenti a Java (e a Node.js) l'accesso alle **reti private** quando compare la richiesta; con il profilo "rete pubblica" broadcast e multicast in ingresso sono bloccati.
- **Ordine di avvio:** prima i ricevitori, poi i mittenti.
- **Rete:** una prova sul solo PC non dimostra il funzionamento fra due PC. Wi-Fi con isolamento dei client, VPN e switch con IGMP snooping senza querier possono bloccare il traffico: annota sempre gruppo, porta, interfaccia e TTL usati. Eventuali modifiche alla rete spettano all'amministratore del laboratorio.

### Gruppi e porte del modulo

| Uso | Destinazione |
|---|---|
| Esempi multicast (Java, Node.js, NIO) | `239.255.0.1:6000` |
| Esempi broadcast | porta `6100` |
| Discovery broadcast | porta `6200` |
| Annunci di servizio | `239.255.0.2:6201` |
| Esercizio a | `239.255.0.10:6010` |
| Esercizio b (chat) | `239.255.0.3:6020` |
| Esercizio c | porta `6200` (compatibile con l'esempio) |
| Esercizio d (sensori) | `239.255.0.4:6030` |

Tutti i gruppi sono nell'ambito locale `239.255.0.0/16` e tutti gli invii usano TTL 1: il traffico non esce dalla rete del laboratorio.

## Navigazione
- [⬅️ Esercitazione Precedente](../05-Socket-UDP/README.md)
- [📑 Torna all'Indice del Corso](../README.md)
- ➡️ Esercitazione Successiva: in preparazione
