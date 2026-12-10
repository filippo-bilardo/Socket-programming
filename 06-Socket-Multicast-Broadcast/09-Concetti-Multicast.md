# 9. Concetti di multicast: indirizzi, gruppi, IGMP e routing

## Introduzione
Finora ogni datagramma aveva un solo destinatario. Molte applicazioni però devono consegnare **gli stessi dati a molti ricevitori**: la quotazione di un titolo a cento terminali, un canale IPTV a migliaia di televisori, l'annuncio "sono una stampante" a tutti i PC di un ufficio. Con l'unicast il mittente dovrebbe inviare cento copie identiche, e la rete le trasporterebbe tutte. Con il **multicast** il mittente invia **una sola copia** a un indirizzo di gruppo, e la rete la duplica solo dove il percorso verso i membri si divide.

Questa guida spiega i concetti su cui si basa la programmazione multicast: indirizzi e gruppi, mappatura sugli indirizzi Ethernet, il protocollo IGMP con cui gli host annunciano l'adesione e i meccanismi con cui i router inoltrano il traffico. Nella [guida successiva](10-Socket-Multicast-Java.md) userai questi concetti con `MulticastSocket`.

## Teoria

### Quattro modi di indirizzare un datagramma

| Modello | Destinatari | Esempio di indirizzo IPv4 | Esempio d'uso |
|---|---|---|---|
| **Unicast** | Uno solo | `192.168.1.20` | Client-server, HTTP, SSH |
| **Broadcast** | Tutti gli host della rete locale | `255.255.255.255`, `192.168.1.255` | DHCP Discover, ARP (a livello 2) |
| **Multicast** | Solo i membri di un gruppo, anche su reti diverse | `239.255.0.1` | IPTV, borsa, mDNS, routing (OSPF) |
| **Anycast** | Il più vicino fra più server con lo stesso indirizzo | `1.1.1.1`, `8.8.8.8` | DNS pubblici, CDN |

```mermaid
flowchart LR
    S[Mittente] -->|1 copia| R1((Router))
    R1 -->|copia| A[Membro A]
    R1 -->|copia| R2((Router))
    R2 -->|copia| B[Membro B]
    R2 -->|copia| C[Membro C]
    R1 -.->|nessuna copia: nessun membro| X[Host non membro]
```

**Definizioni chiave**
- **Gruppo multicast**: un indirizzo IP di classe D (IPv4 `224.0.0.0/4`) o `ff00::/8` (IPv6) che identifica un insieme di ricevitori, non un host.
- **Membro**: un'interfaccia di rete che ha aderito (*join*) al gruppo. Un host può essere membro di più gruppi e su più interfacce.
- **Sorgente**: chi invia al gruppo. **Non serve essere membri per inviare**, e i membri non conoscono a priori le sorgenti.
- **ASM (Any-Source Multicast)**: il ricevitore riceve da qualunque sorgente del gruppo.
- **SSM (Source-Specific Multicast)**: il ricevitore sceglie anche la sorgente; il "canale" è la coppia *(S, G)*. Intervallo dedicato `232.0.0.0/8`.
- **Ambito (scope)**: fin dove può arrivare il traffico (link, sito, organizzazione, globale).

Il multicast IP viaggia su **UDP**: niente connessione, niente conferme, niente ritrasmissioni. Tutto ciò che hai visto nel [modulo 05](../05-Socket-UDP/README.md) (perdita, duplicati, ordine, dimensione dei datagrammi) vale anche qui.

### Indirizzi multicast IPv4

Lo spazio `224.0.0.0 – 239.255.255.255` (la vecchia "classe D") è suddiviso dalla IANA ([RFC 5771](https://www.rfc-editor.org/rfc/rfc5771.html)):

| Intervallo | Nome | Note |
|---|---|---|
| `224.0.0.0/24` | Local Network Control | Mai inoltrati dai router, qualunque sia il TTL. Es. `224.0.0.1` tutti gli host, `224.0.0.2` tutti i router, `224.0.0.5` OSPF, `224.0.0.22` IGMPv3, `224.0.0.251` mDNS |
| `224.0.1.0/24` | Internetwork Control | Protocolli che attraversano i router, es. `224.0.1.1` NTP |
| `224.0.2.0 – 238.255.255.255` | Globali (ASM) | Assegnati dalla IANA o tramite GLOP (`233.0.0.0/8`) |
| `232.0.0.0/8` | Source-Specific Multicast | Richiede il join con indicazione della sorgente (IGMPv3) |
| `239.0.0.0/8` | Administratively Scoped ([RFC 2365](https://www.rfc-editor.org/rfc/rfc2365.html)) | Uso privato, come gli indirizzi RFC 1918 per l'unicast |
| `239.255.0.0/16` | Local Scope | Il più piccolo ambito amministrativo: **quello degli esempi del corso** |
| `239.192.0.0/14` | Organization Local Scope | Per un'intera organizzazione |

> ⚠️ Negli esperimenti usa sempre gruppi in `239.255.0.0/16`. Un indirizzo scelto a caso fra quelli globali o in `224.0.0.0/24` potrebbe disturbare protocolli reali (routing, mDNS, NTP).

### Indirizzi multicast IPv6

In IPv6 il **broadcast non esiste**: è sostituito da gruppi multicast. Gli indirizzi iniziano con `ff` e il quarto carattere esadecimale indica l'ambito:

| Prefisso | Ambito | Esempi |
|---|---|---|
| `ff01::/16` | Interfaccia (solo lo stesso host) | `ff01::1` |
| `ff02::/16` | Link locale | `ff02::1` tutti i nodi (sostituisce il broadcast), `ff02::2` tutti i router, `ff02::fb` mDNS |
| `ff05::/16` | Sito | `ff05::2` tutti i router del sito |
| `ff08::/16` | Organizzazione | |
| `ff0e::/16` | Globale | `ff0e::101` NTP |

In IPv6 l'ambito è scritto nell'indirizzo stesso, mentre in IPv4 lo si deduce dall'intervallo. Gli esempi del corso usano IPv4, ma le classi Java (`MulticastSocket`, `DatagramChannel`) funzionano anche con gruppi IPv6.

### Dal gruppo IP all'indirizzo Ethernet

Su una rete Ethernet o Wi-Fi il frame deve avere un MAC di destinazione. Per il multicast IPv4 la regola ([RFC 1112](https://www.rfc-editor.org/rfc/rfc1112.html)) è:

```text
MAC = 01:00:5e  +  bit 0  +  i 23 bit meno significativi del gruppo

239.255.0.1  =  11101111.1|1111111.00000000.00000001
                          └──── 23 bit ───────────┘
MAC          =  01:00:5e:7f:00:01
```

Un indirizzo IPv4 multicast ha 28 bit variabili, ma nel MAC ne entrano solo 23: **32 gruppi diversi condividono lo stesso MAC**. Per esempio `239.255.0.1`, `239.127.0.1` e `224.127.0.1` producono tutti `01:00:5e:7f:00:01`. La scheda di rete accetta i frame per quel MAC e il sistema operativo scarta poi quelli di gruppi a cui nessuno ha aderito. Per questo è meglio evitare gruppi che differiscono solo nei bit "persi".

In IPv6 il MAC è `33:33` seguito dagli ultimi 32 bit del gruppo, es. `ff02::1` → `33:33:00:00:00:01`.

### IGMP: come un host aderisce a un gruppo

Il router di una rete deve sapere **se** sulla sua rete c'è almeno un membro di un gruppo, per decidere se inoltrarvi il traffico. Lo scopre con l'**Internet Group Management Protocol** (IGMP, IPv4) o il **Multicast Listener Discovery** (MLD, IPv6). IGMP viaggia direttamente su IP (protocollo 2), con TTL 1: non esce mai dalla rete locale.

| Messaggio | Chi lo invia | A cosa serve |
|---|---|---|
| **Membership Query** generale | Router (il *querier*), periodicamente (125 s per default) a `224.0.0.1` | "Chi è membro di qualche gruppo?" |
| **Membership Query** specifica | Router | "C'è ancora qualcuno nel gruppo G?" (dopo un Leave) |
| **Membership Report** | Host | "Sono membro del gruppo G". Viene inviato subito al join e in risposta alle query |
| **Leave Group** (IGMPv2) | Host | "Lascio il gruppo G" |

```mermaid
sequenceDiagram
    participant App as Applicazione Java
    participant H as Sistema operativo dell'host
    participant R as Router (querier)
    App->>H: joinGroup(239.255.0.1, eth0)
    H->>R: IGMP Membership Report (239.255.0.1)
    Note over R: inizia a inoltrare 239.255.0.1 su questa rete
    loop ogni 125 s
        R->>H: Membership Query generale (224.0.0.1)
        H->>R: Membership Report (239.255.0.1)
    end
    App->>H: leaveGroup / close()
    H->>R: Leave Group (IGMPv2) o Report con modalità INCLUDE vuota (IGMPv3)
    R->>H: Query specifica di gruppo
    Note over R: nessuna risposta: smette di inoltrare
```

Le versioni del protocollo:
- **IGMPv1** ([RFC 1112](https://www.rfc-editor.org/rfc/rfc1112.html)): join e query; l'uscita viene rilevata solo per timeout.
- **IGMPv2** ([RFC 2236](https://www.rfc-editor.org/rfc/rfc2236.html)): aggiunge il messaggio *Leave* e le query specifiche, per uscite più rapide.
- **IGMPv3** ([RFC 3376](https://www.rfc-editor.org/rfc/rfc3376.html)): aggiunge il **filtro sulle sorgenti** (modalità INCLUDE/EXCLUDE), necessario per SSM. È la versione predefinita di Linux, Windows e macOS.

> ℹ️ L'applicazione non invia mai messaggi IGMP: lo fa il sistema operativo quando chiami `joinGroup`/`leaveGroup`, quando il socket viene chiuso o quando il processo termina.

### IGMP snooping

Uno switch senza funzioni multicast tratta un frame con MAC `01:00:5e:...` come un broadcast e lo inoltra **su tutte le porte**. Gli switch gestiti fanno **IGMP snooping**: osservano i Report e inoltrano il gruppo solo alle porte dove c'è un membro. Lo snooping richiede però che sulla rete ci sia un *querier* (router o switch configurato): senza query periodiche alcuni switch, dopo qualche minuto, smettono di inoltrare il gruppo e il multicast "si ferma da solo". È un problema tipico dei laboratori, da segnalare all'amministratore di rete.

### Routing multicast

Fuori dalla rete locale servono router con protocolli multicast. I concetti essenziali:
- **Albero di distribuzione**: il percorso dalla sorgente ai membri. Il router duplica il pacchetto solo dove l'albero si ramifica.
- **RPF (Reverse Path Forwarding)**: un router accetta un pacchetto multicast solo se arriva dall'interfaccia che userebbe per raggiungere la sorgente. Così si evitano cicli senza tabelle per ogni destinatario.
- **PIM-SM (Sparse Mode)**: i membri sono pochi e sparsi. Il traffico parte da un punto d'incontro, il *Rendezvous Point* (RP), poi passa all'albero più corto dalla sorgente.
- **PIM-DM (Dense Mode)**: inonda la rete e "pota" (prune) i rami senza membri. Adatto solo a reti piccole con molti membri.
- **PIM-SSM**: con SSM il ricevitore indica la sorgente, quindi non serve un RP.

Il multicast **non è disponibile sulla Internet pubblica** per gli utenti comuni: i provider non lo inoltrano fra loro. Si usa nelle reti aziendali, negli operatori (IPTV), nei data center e nelle reti locali.

### TTL e ambito

Il **TTL** di un datagramma multicast limita il numero di router attraversati: ogni router lo decrementa e scarta il pacchetto quando arriva a zero.

| TTL | Effetto |
|---|---|
| 0 | Il datagramma resta sull'host (solo loopback) |
| 1 | Resta sulla rete locale: nessun router lo inoltra. **Valore predefinito di `MulticastSocket`** |
| > 1 | Può attraversare router configurati per il multicast |

Le vecchie convenzioni ("32 = sito, 64 = regione, 128 = continente") sono solo indicative: il TTL conta i salti (hop), non i chilometri. Per confinare davvero il traffico si usano gli **ambiti amministrativi** (`239.0.0.0/8`): i router di confine sono configurati per non farli uscire, qualunque sia il TTL.

### Classi Java coinvolte

| Classe / metodo | Uso |
|---|---|
| `InetAddress.isMulticastAddress()` | Verifica che l'indirizzo sia un gruppo |
| `isMCLinkLocal()`, `isMCSiteLocal()`, `isMCOrgLocal()`, `isMCGlobal()`, `isMCNodeLocal()` | Ambito del gruppo |
| `NetworkInterface.supportsMulticast()` | La scheda può fare join? |
| `NetworkInterface.getNetworkInterfaces()` | Elenco delle schede fra cui scegliere |
| `MulticastSocket`, `DatagramChannel` | Join, leave e ricezione (guida 10) |

### Osservare gruppi e IGMP

| Scopo | Linux | Windows (PowerShell/cmd) | macOS |
|---|---|---|---|
| Gruppi a cui l'host ha aderito | `ip maddr show` | `netsh interface ipv4 show joins` | `netstat -g` |
| Messaggi IGMP | `sudo tcpdump -i eth0 -n igmp` | Wireshark, filtro `igmp` | `sudo tcpdump -n igmp` |
| Traffico di un gruppo | `sudo tcpdump -i eth0 -n host 239.255.0.1` | Wireshark, filtro `ip.dst == 239.255.0.1` | `sudo tcpdump -n host 239.255.0.1` |

Avvia un ricevitore della guida 10 e controlla con `ip maddr show` che il gruppo compaia sotto l'interfaccia scelta; quando il ricevitore termina, il gruppo scompare.

## 🔗 Esempi di Riferimento

- [Esempio 01: Indirizzi multicast e interfacce](./esempi/09.01-indirizzi-multicast/IndirizziMulticast.java) - Classifica indirizzi IPv4/IPv6 (tipo, ambito, categoria IANA), calcola il MAC multicast ed evidenzia i gruppi che lo condividono; elenca le interfacce con il loro supporto al multicast. Non invia pacchetti. Possibile output (estratto):
  ```text
  Indirizzo         Tipo        Ambito                Categoria                         MAC Ethernet
  224.0.0.251       multicast   link-local            controllo rete locale (no TTL>1)  01:00:5e:00:00:fb
  232.1.2.3         multicast   globale               Source-Specific Multicast (SSM)   01:00:5e:01:02:03
  239.255.0.1       multicast   site-local            ambito locale (RFC 2365)          01:00:5e:7f:00:01
  224.127.0.1       multicast   globale               multicast globale (ASM)           01:00:5e:7f:00:01
  ff02::1           multicast   link-local            IPv6 tutti i nodi del link        33:33:00:00:00:01
  ⚠️ Stesso MAC 01:00:5e:7f:00:01 per: 239.255.0.1, 224.127.0.1, 239.127.0.1

  Interfacce attive con IPv4:
  eth0     loopback=false multicast=true  IPv4=192.168.1.20
  lo       loopback=true  multicast=false IPv4=127.0.0.1
  ```

## 💡 Best Practices, Tips & Tricks

- Per esperimenti e applicazioni interne usa gruppi in **`239.255.0.0/16`** (ambito locale) e concorda con i colleghi gruppo e porta.
- Evita gruppi che collidono sullo stesso MAC con gruppi molto trafficati: la scheda riceverebbe frame inutili.
- Usa **TTL 1** finché non hai un motivo preciso per attraversare un router.
- Il multicast resta **UDP**: prevedi numeri di sequenza se devi accorgerti delle perdite.
- Su PC con più schede (Wi-Fi, VPN, macchine virtuali) **scegli esplicitamente l'interfaccia**: il join avviene su una scheda, non "sull'host".
- Se il multicast funziona fra due PC per qualche minuto e poi si ferma, sospetta l'IGMP snooping senza querier.

⚠️ **Errori comuni da evitare**:
- Pensare che il mittente debba aderire al gruppo per inviare.
- Confondere l'indirizzo del gruppo con l'indirizzo della propria scheda di rete.
- Aspettarsi che il multicast attraversi Internet o una VPN qualunque.
- Usare indirizzi di `224.0.0.0/24` con TTL > 1 sperando che vengano inoltrati.

## 🧠 Verifica dell'Apprendimento

### Domande a Scelta Multipla

1. **Che cosa identifica l'indirizzo `239.255.0.1`?**  
    a) Un host della rete locale  
    b) Un gruppo di ricevitori, in ambito locale amministrativo  
    c) Il router predefinito

2. **Quale protocollo usa un host IPv4 per comunicare al router che vuole ricevere un gruppo?**  
    a) ICMP  
    b) IGMP  
    c) ARP

3. **Perché `239.255.0.1` e `224.127.0.1` possono creare interferenze sulla stessa rete Ethernet?**  
    a) Perché sono lo stesso gruppo IP  
    b) Perché vengono mappati sullo stesso indirizzo MAC multicast  
    c) Perché usano la stessa porta

### Risposte alle Domande
1. **Risposta corretta: b)** È un gruppo dello spazio `239.255.0.0/16` (Local Scope, RFC 2365), adatto agli esperimenti.
2. **Risposta corretta: b)** Il sistema operativo invia un IGMP Membership Report quando l'applicazione fa join; in IPv6 l'equivalente è MLD.
3. **Risposta corretta: b)** Nel MAC entrano solo i 23 bit meno significativi del gruppo: i due indirizzi producono `01:00:5e:7f:00:01`, e le schede ricevono i frame di entrambi.

### Proposte di Esercizi
- *Esercizio 1 (Facile):* Calcola a mano il MAC multicast di `239.1.2.3` e `224.0.0.22`, poi verifica con `java IndirizziMulticast 239.1.2.3 224.0.0.22`.
- *Esercizio 2 (Intermedio):* Avvia un ricevitore della guida 10 e cattura con Wireshark o tcpdump (filtro `igmp`) il Membership Report inviato al join e il messaggio inviato all'uscita. Annota versione IGMP, gruppo e indirizzo di destinazione.
- *Esercizio 3 (Avanzato):* Estendi `IndirizziMulticast` perché, dato un gruppo, elenchi tutti i 32 gruppi IPv4 che condividono il suo MAC.

## Navigazione del Corso
- [📑 Torna all'Indice del Corso](../README.md)
- [⬅️ Guida Precedente](../05-Socket-UDP/08-UDP-Performance.md)
- [➡️ Guida Successiva](10-Socket-Multicast-Java.md)
