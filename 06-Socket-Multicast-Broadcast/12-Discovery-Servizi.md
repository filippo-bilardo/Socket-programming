# 12. Discovery di servizi su UDP

## Introduzione
In una rete locale un client spesso **non conosce l'indirizzo del server**: una stampante appena collegata, un televisore che deve trovare il telefono da cui ricevere un video, un gioco che cerca le partite aperte nel laboratorio. Chiedere all'utente di digitare un IP è scomodo e fragile, perché con DHCP gli indirizzi cambiano. Il **discovery** risolve il problema con le tecniche delle guide precedenti: il client chiede "chi offre questo servizio?" in broadcast o multicast, oppure i servizi si annunciano periodicamente.

Questa guida presenta i due schemi fondamentali, li confronta con i protocolli reali (DHCP, mDNS/DNS-SD, SSDP) e analizza due implementazioni complete in Java.

## Teoria

### Due schemi di discovery

| Schema | Come funziona | Pro | Contro |
|---|---|---|---|
| **Attivo** (richiesta/risposta) | Il client invia una richiesta in broadcast o multicast; ogni servizio risponde in **unicast** al client | Risultato subito, nessun traffico quando nessuno cerca | Chi si accende dopo la ricerca non viene visto; molte risposte insieme |
| **Passivo** (annunci) | Ogni servizio invia periodicamente un annuncio a un gruppo; i client mantengono una cache con **scadenza** | Il client resta aggiornato; si accorge di chi entra e di chi esce | Traffico continuo; ritardo pari all'intervallo fra annunci |

I protocolli reali li combinano: all'avvio un servizio si annuncia subito, il client all'avvio fa una richiesta, e poi gli annunci periodici mantengono aggiornate le cache.

### Schema attivo: richiesta broadcast, risposta unicast

```mermaid
sequenceDiagram
    participant C as Scanner (porta effimera 50123)
    participant A as Responder A (porta 6200)
    participant B as Responder B (porta 6200)
    C->>A: DISCOVER|uuid (a 192.168.1.255:6200)
    C->>B: (stesso datagramma broadcast)
    A-->>C: DEVICE|uuid|pc-lab-01|Linux (unicast a 192.168.1.10:50123)
    B-->>C: DEVICE|uuid|pc-lab-07|Windows 11 (unicast)
    Note over C: finestra di 2 s, poi elenco dei dispositivi trovati
```

Decisioni di progetto dell'[esempio](./esempi/12.01-discovery/NetworkDiscoveryBroadcast.java):
- **Nonce (UUID).** Ogni scansione genera un identificativo casuale che il responder ripete nella risposta. Lo scanner scarta le risposte con un UUID diverso, cioè quelle di scansioni precedenti o di altri programmi. Il nonce serve a **correlare** le risposte, non è una password.
- **Risposta all'indirizzo sorgente.** Il responder risponde a `packet.getSocketAddress()`, cioè all'IP e alla porta effimera da cui è partita la richiesta. Non risponde in broadcast, che farebbe ricevere la risposta a tutti.
- **Scadenza unica.** La finestra di ricezione è di 2 secondi in totale: ogni `receive()` usa `setSoTimeout()` con il **tempo residuo**, così un flusso di datagrammi estranei non prolunga la scansione all'infinito.
- **Deduplicazione.** Le risposte sono raccolte in una mappa indicizzata per IP: un responder che risponde due volte compare una volta sola.
- **Codifica dei campi.** Nome host e sistema operativo sono codificati con `URLEncoder`: un carattere `|` nel nome non rompe il formato.
- **Broadcast dal CIDR.** Lo scanner calcola il broadcast dal prefisso (`192.168.1.0/24` → `192.168.1.255`), senza supporre /24.

### Schema passivo: annunci multicast con scadenza

```mermaid
sequenceDiagram
    participant S as Announcer (WebLab, HTTP, 8080)
    participant G as Gruppo 239.255.0.2:6201
    participant D as Discoverer (cache)
    loop ogni 5 s
        S->>G: ANNOUNCE|WebLab|HTTP|8080
        G->>D: copia
        Note over D: aggiorna la voce e l'istante di ricezione
    end
    Note over S: l'announcer si ferma
    Note over D: dopo oltre 15 s senza annunci: SCADUTO
```

Decisioni di progetto dell'[esempio](./esempi/12.01-discovery/ServiceDiscoveryMulticast.java):
- **L'indirizzo è la sorgente del datagramma.** Il messaggio contiene nome, tipo e porta del servizio, ma l'IP viene preso da `packet.getAddress()`. Un campo "indirizzo" nel testo potrebbe essere sbagliato o falsificato.
- **Scadenza = 3 intervalli di annuncio.** Con annunci ogni 5 s e scadenza a 15 s, la perdita di uno o due datagrammi non fa sparire il servizio.
- **Orologio monotono.** L'età di una voce è misurata con `System.nanoTime()` sul ricevitore. L'ora del mittente non serve: gli orologi dei PC possono differire, e `nanoTime()` non risente dei cambi dell'ora di sistema.
- **Identità dell'istanza.** Una voce è identificata da nome, tipo, IP e porta: lo stesso nome su due PC indica due istanze diverse.
- **Concorrenza.** Un thread riceve, un `ScheduledExecutorService` rimuove le voci scadute; la cache è una `ConcurrentHashMap`. La rimozione usa `remove(chiave, valore)`, così non cancella un aggiornamento arrivato nel frattempo.

### I protocolli reali

| Protocollo | Trasporto | Uso |
|---|---|---|
| **DHCP** ([RFC 2131](https://www.rfc-editor.org/rfc/rfc2131.html)) | Broadcast UDP, porte 67/68 | Il client senza indirizzo invia DHCPDISCOVER a `255.255.255.255`: è il caso tipico in cui il broadcast è indispensabile |
| **mDNS + DNS-SD** ([RFC 6762](https://www.rfc-editor.org/rfc/rfc6762.html), [RFC 6763](https://www.rfc-editor.org/rfc/rfc6763.html)) | Multicast `224.0.0.251` / `ff02::fb`, porta 5353 | Nomi `.local` e servizi come `_ipp._tcp` (stampanti), `_airplay._tcp`, `_googlecast._tcp`. Implementazioni: Bonjour (Apple, Windows), Avahi (Linux) |
| **SSDP / UPnP** | Multicast `239.255.255.250`, porta 1900 | Router, smart TV, media server: richiesta `M-SEARCH` e annunci `NOTIFY` in formato HTTP su UDP |
| **WS-Discovery** | Multicast `239.255.255.250`, porta 3702 | Stampanti e dispositivi in reti Windows |

Per vedere il discovery reale nella tua rete:

```bash
avahi-browse -a -t            # Linux (pacchetto avahi-utils): tutti i servizi mDNS
dns-sd -B _http._tcp          # macOS, o Windows con Bonjour installato
```

In Wireshark i filtri `mdns` e `ssdp` mostrano il traffico di questi protocolli: in quasi ogni rete domestica o aziendale ce n'è.

> ℹ️ Gli esempi di questa guida usano **protocolli didattici**, più semplici di mDNS/DNS-SD. Per un'applicazione reale conviene usare una libreria esistente (in Java, ad esempio JmDNS) invece di inventare un nuovo formato.

### Sicurezza e affidabilità

- **Nessuna autenticazione.** Chiunque nella rete può rispondere o annunciarsi con il nome di un altro servizio. Il discovery dice *dove* si trova un servizio, non *se* è affidabile: la connessione successiva deve autenticare il server (TLS, credenziali).
- **Esposizione di informazioni.** Le risposte rivelano nome dell'host e sistema operativo a tutta la rete: pubblica solo ciò che serve.
- **Amplificazione.** Una richiesta breve che produce molte risposte grandi può essere sfruttata. Le risposte devono essere brevi e le richieste non valide devono essere ignorate.
- **Esiti incerti.** Un dispositivo che non risponde può essere spento, avere il programma chiuso, un firewall attivo, oppure la richiesta o la risposta possono essere andate perse. Il discovery **non dimostra** che un host sia assente, né ricostruisce la topologia della rete.
- **Ambito.** Broadcast e multicast con TTL 1 restano nella rete locale: il discovery fra reti diverse richiede configurazioni specifiche (per esempio un proxy mDNS) o un registro centrale (DNS, server di configurazione).

## 🔗 Esempi di Riferimento

- [Esempio 01: NetworkDiscoveryBroadcast](./esempi/12.01-discovery/NetworkDiscoveryBroadcast.java) - Schema attivo: richiesta broadcast `DISCOVER|UUID` e risposte unicast `DEVICE|UUID|nome|os` sulla porta 6200. Con `respond` su due PC e `scan 192.168.1.0/24`:
  ```text
  TROVATO 192.168.1.20 nome=pc-lab-01 os=Linux risposta_ms=3
  TROVATO 192.168.1.31 nome=pc-lab-07 os=Windows 11 risposta_ms=5
  TOTALE 2
  ```
- [Esempio 02: ServiceDiscoveryMulticast](./esempi/12.01-discovery/ServiceDiscoveryMulticast.java) - Schema passivo: annunci ogni 5 s su `239.255.0.2:6201`, cache con scadenza a 15 s. Con `discoverer` in un terminale e `announcer WebLab HTTP 8080 6` in un altro:
  ```text
  PRONTO discoverer 239.255.0.2:6201 interfaccia=eth0
  SERVIZIO WebLab (HTTP) @ 192.168.1.20:8080
  SERVIZIO WebLab (HTTP) @ 192.168.1.20:8080
  SCADUTO WebLab (HTTP) @ 192.168.1.20:8080
  ```
- [Esercizio c: discovery broadcast](./esercizi/c-DiscoveryBroadcast/README.md) - Riprogettare lo scanner rispettando gli stessi requisiti.

## 💡 Best Practices, Tips & Tricks

- Rispondi alle richieste **in unicast**, all'indirizzo e porta sorgente.
- Usa un **nonce** per correlare risposte e richieste, e una **scadenza unica** per la raccolta.
- Prendi l'IP del servizio dalla **sorgente del datagramma**.
- Negli annunci fissa la **scadenza ad almeno 3 intervalli**, e misura l'età con `System.nanoTime()`.
- Combina i due schemi: annuncio all'avvio + richiesta all'avvio del client + annunci periodici.
- Dopo il discovery, **autentica** il servizio prima di inviargli dati.

⚠️ **Errori comuni da evitare**:
- Considerare spento un dispositivo che non ha risposto a una sola richiesta.
- Lasciare in cache per sempre i servizi che non si annunciano più.
- Prolungare la finestra di ricezione a ogni datagramma estraneo.
- Pubblicare nelle risposte informazioni sensibili.

## 🧠 Verifica dell'Apprendimento

### Domande a Scelta Multipla

1. **Nello schema "richiesta broadcast, risposta unicast", a chi risponde il responder?**  
    a) All'indirizzo di broadcast, così tutti sanno della sua presenza  
    b) All'indirizzo e porta sorgente della richiesta  
    c) Al gruppo multicast del servizio

2. **Perché la cache degli annunci misura l'età delle voci con `System.nanoTime()` del ricevitore?**  
    a) Perché gli orologi dei PC possono differire e l'ora di sistema può cambiare  
    b) Perché `nanoTime()` è sincronizzato via NTP  
    c) Perché il mittente non può inviare numeri

3. **Quale protocollo reale usa il multicast `224.0.0.251` sulla porta 5353?**  
    a) DHCP  
    b) mDNS  
    c) SSDP

### Risposte alle Domande
1. **Risposta corretta: b)** La risposta unicast raggiunge solo lo scanner, sulla sua porta effimera, senza disturbare gli altri host.
2. **Risposta corretta: a)** Un orologio monotono locale misura correttamente il tempo trascorso dall'ultimo annuncio, indipendentemente dall'ora del mittente.
3. **Risposta corretta: b)** mDNS (con DNS-SD) usa `224.0.0.251:5353`; DHCP usa il broadcast sulle porte 67/68 e SSDP `239.255.255.250:1900`.

### Proposte di Esercizi
- *Esercizio 1 (Facile):* Avvia `respond` su due PC del laboratorio e scansiona la rete; cattura richiesta e risposte con Wireshark e compila una tabella con IP e porte di origine e destinazione, UUID e tempi.
- *Esercizio 2 (Intermedio):* Aggiungi a `DEVICE` la porta di un servizio TCP (per esempio un echo server del modulo 03) e fai connettere automaticamente lo scanner al primo dispositivo trovato.
- *Esercizio 3 (Avanzato):* Combina i due schemi: all'avvio il discoverer invia una richiesta `QUERY|tipo` sul gruppo e ogni announcer del tipo richiesto risponde subito con il proprio annuncio, senza attendere il periodo di 5 s.

## Navigazione del Corso
- [📑 Torna all'Indice del Corso](../README.md)
- [⬅️ Guida Precedente](11-Broadcast-Networking.md)
- [➡️ Esercizi del modulo](esercizi/README.md)
