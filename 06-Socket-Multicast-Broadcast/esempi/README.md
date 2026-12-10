# Esempi — Multicast, broadcast e discovery

Ogni cartella è un esempio indipendente: compila ed esegui **dalla cartella dell'esempio**. Gli esempi Java richiedono JDK 11+, quelli Node.js usano solo moduli integrati (niente `npm install`). Le versioni Java e Node.js dello stesso esempio usano lo stesso formato e possono essere incrociate.

> ℹ️ Per provare tutto su un solo PC imposta in **ogni terminale** `MULTICAST_IFACE=127.0.0.1` (Linux/macOS: `export MULTICAST_IFACE=127.0.0.1`; PowerShell: `$env:MULTICAST_IFACE="127.0.0.1"`). Per le prove fra PC usa l'IPv4 della scheda di rete. Avvia sempre prima i ricevitori.

## 09.01 — Indirizzi multicast (guida 09)

```bash
cd 09.01-indirizzi-multicast
javac -encoding UTF-8 IndirizziMulticast.java
java IndirizziMulticast                       # elenco predefinito
java IndirizziMulticast 239.1.2.3 ff02::fb    # indirizzi a scelta
```
Non invia pacchetti: classifica gli indirizzi, calcola il MAC multicast ed elenca le interfacce.

## 10.01 — Multicast in Java (guida 10)

```bash
cd 10.01-multicast-java
javac -encoding UTF-8 *.java
java MulticastReceiver 239.255.0.1 6000 3          # terminale 1 (e 2: più ricevitori)
java MulticastSender 239.255.0.1 6000 3 1000 1     # terminale 3: gruppo porta conteggio intervallo TTL
```

Ricevitore NIO, con filtro facoltativo sulla sorgente (Source-Specific Multicast):
```bash
java MulticastChannelReceiver 239.255.0.1 6000 3                 # tutte le sorgenti
java MulticastChannelReceiver 239.255.0.1 6000 3 192.168.1.20    # solo da 192.168.1.20
```

Output di un ricevitore con tre messaggi:
```text
PRONTO gruppo 239.255.0.1:6000 interfaccia=lo (127.0.0.1)
RICEVUTO da 127.0.0.1:48705 (25 byte): MULTICAST|1|1796917220405
RICEVUTO da 127.0.0.1:48705 (25 byte): MULTICAST|2|1796917220619
RICEVUTO da 127.0.0.1:48705 (25 byte): MULTICAST|3|1796917220819
LASCIATO il gruppo 239.255.0.1
```

## 10.02 — Multicast in Node.js (guida 10)

```bash
cd 10.02-multicast-js
node multicast-receiver.js 239.255.0.1 6000 3
node multicast-sender.js 239.255.0.1 6000 3 1000 1
```
`multicast-support.js` contiene la scelta dell'interfaccia, equivalente a `MulticastSupport.java`. Prova anche le combinazioni Java → Node.js e Node.js → Java.

## 11.01 — Broadcast in Java (guida 11)

```bash
cd 11.01-broadcast-java
javac -encoding UTF-8 *.java
java BroadcastAddresses                            # broadcast di ogni scheda
java BroadcastAddresses 192.168.10.20/25           # calcolo da CIDR
java BroadcastReceiver 6100 3                      # terminale 1
java BroadcastSender 192.168.1.20/24 6100 3 1000   # terminale 2: destinazione porta conteggio intervallo
```
La destinazione può essere `255.255.255.255`, un broadcast diretto o un CIDR. Per una prova sul solo PC (Linux) usa `127.255.255.255`. Sullo stesso PC può ascoltare un solo ricevitore per porta.

## 11.02 — Broadcast in Node.js (guida 11)

```bash
cd 11.02-broadcast-js
node broadcast-receiver.js 6100 3
node broadcast-sender.js 192.168.1.20/24 6100 3 1000
```

## 12.01 — Discovery (guida 12)

```bash
cd 12.01-discovery
javac -encoding UTF-8 *.java

# Richiesta broadcast, risposta unicast (porta 6200)
java NetworkDiscoveryBroadcast respond             # su ogni PC da trovare
java NetworkDiscoveryBroadcast scan 192.168.1.0/24 # sostituisci con la rete reale
java NetworkDiscoveryBroadcast scan 127.0.0.1      # verifica del protocollo sul solo PC

# Annunci multicast con scadenza (239.255.0.2:6201)
java ServiceDiscoveryMulticast discoverer
java ServiceDiscoveryMulticast announcer WebLab HTTP 8080
java ServiceDiscoveryMulticast both WebLab HTTP 8080 6     # prova finita di 6 s sul solo PC
```

Output di `both WebLab HTTP 8080 6` con `MULTICAST_IFACE=127.0.0.1`:
```text
PRONTO discoverer 239.255.0.2:6201 interfaccia=lo
PRONTO announcer 239.255.0.2:6201
SERVIZIO WebLab (HTTP) @ 127.0.0.1:8080
SERVIZIO WebLab (HTTP) @ 127.0.0.1:8080
```

## Problemi frequenti

| Sintomo | Controlla |
|---|---|
| Il ricevitore non riceve nulla | Stesso gruppo e porta? `MULTICAST_IFACE` uguale in tutti i terminali? Ricevitore avviato prima del mittente? |
| Funziona su un PC, non fra due PC | Interfaccia (spesso viene scelta la VPN), firewall in ingresso, Wi-Fi ospiti con isolamento dei client |
| `BindException` sul secondo ricevitore broadcast | Normale: un solo ricevitore broadcast per porta e per PC |
| `EACCES` in Node.js inviando in broadcast | Manca `setBroadcast(true)` |
| `Network interface not configured for IPv4` | `MULTICAST_IFACE` indica una scheda senza IPv4 o non attiva |

[Indice del modulo](../README.md) · [Esercizi](../esercizi/README.md)
