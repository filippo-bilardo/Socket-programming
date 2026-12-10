# 🎓 ESERCITAZIONE: Socket UDP Multicast in Node.js "Chat Multicast"

> *Verifica delle competenze su multicast UDP e programmazione a eventi - Sistemi e Reti 3*

È la versione **Node.js** dell'[esercizio b](README.md). Il protocollo è lo stesso della versione Java, quindi le due chat possono dialogare fra loro.

---

## 📋 **INFORMAZIONI GENERALI**

**Materia:** Sistemi e Reti  
**Argomento:** Socket UDP multicast in Node.js (`node:dgram`)  
**Tempo stimato:** 2-3 ore  
**Difficoltà:** ⭐⭐⭐ (Intermedia)  
**Modalità:** Individuale o a coppie  

---

## 🎯 **OBIETTIVI DIDATTICI**

Al termine di questa esercitazione lo studente sarà in grado di:

- ✅ **Creare** un socket UDP in Node.js e aderire a un gruppo multicast su un'interfaccia scelta
- ✅ **Inviare** datagrammi a un gruppo controllando TTL, interfaccia e loopback
- ✅ **Gestire** la ricezione con il modello a eventi (`'message'`), senza thread
- ✅ **Applicare** un protocollo testuale con campi codificati, identità dell'istanza e numeri di sequenza
- ✅ **Garantire** l'interoperabilità con un programma Java che usa lo stesso protocollo
- ✅ **Gestire** una chiusura ordinata: ultimo messaggio inviato, leave del gruppo, chiusura del socket
- ✅ **Documentare** e testare un'applicazione distribuita senza server

---

## 📚 **PREREQUISITI**

### Conoscenze Teoriche Richieste:
- 📡 **Multicast:** gruppi, join/leave, TTL, interfaccia ([guida 09](../../09-Concetti-Multicast.md) e [guida 10](../../10-Socket-Multicast-Java.md))
- 🟨 **JavaScript:** funzioni freccia, callback, `Map`, `Buffer`, gestione degli eventi
- 🔄 **Modello a eventi di Node.js:** una sola coda di eventi; le callback non devono bloccare
- 📝 **Stringhe e codifiche:** UTF-8, lunghezza in byte e in caratteri, codifica URL

### Strumenti Necessari:
- 🟩 **Node.js** versione LTS recente (18 o successiva); nessun pacchetto npm
- ☕ **Java JDK** 11+ per le prove di interoperabilità con [MulticastChat.java](MulticastChat.java)
- 💻 **Editor** (VS Code o simile) e **terminale**

---

## 📖 **TRACCIA DELL'ESERCIZIO**

### 🚀 **Applicazione: "Chat Multicast"**

Realizzare una chat **senza server**, in cui ogni partecipante è un'istanza dello stesso programma:

1. **Ogni ISTANZA:**
   - Aderisce al gruppo `239.255.0.3`, porta `6020`, sull'interfaccia scelta (`MULTICAST_IFACE`)
   - Invia con TTL 1 un messaggio `JOIN` all'avvio, un `MSG` per ogni riga scritta, un `LEAVE` all'uscita
   - Riceve i messaggi degli altri partecipanti e li stampa
   - Riconosce e **non mostra** i propri messaggi (il loopback multicast li fa tornare indietro)
   - Segnala i messaggi persi grazie ai numeri di sequenza; ignora duplicati e messaggi fuori ordine
   - Scarta i messaggi malformati o troppo lunghi senza fermarsi
   - Termina con `/quit`, con la fine dell'input o con Ctrl+C, **chiudendo solo sé stessa**

### Protocollo e materiale disponibile

Il programma è **da completare**: sono forniti lo scheletro [multicast-chat.js](multicast-chat.js), con i TODO numerati da 1 a 8, e l'utility [multicast-support.js](multicast-support.js), che sceglie l'interfaccia. Prima del completamento lo scheletro termina con `TODO: ...`.

Ogni messaggio è un datagramma UTF-8 di al massimo **1024 byte**, con 5 campi separati da `|`:

```text
TIPO|id-istanza|seq|nome|testo
```

| Campo | Contenuto |
|---|---|
| `TIPO` | `JOIN`, `MSG` o `LEAVE` |
| `id-istanza` | UUID generato all'avvio con `crypto.randomUUID()` |
| `seq` | 1, 2, 3, … per ogni messaggio inviato dall'istanza, compresi `JOIN` e `LEAVE` |
| `nome` | Nome visualizzato, codificato |
| `testo` | Testo codificato; vuoto per `JOIN` e `LEAVE` |

**Codifica dei campi.** La versione Java usa `URLEncoder`/`URLDecoder`; in JavaScript lo scheletro fornisce già funzioni compatibili:

```javascript
const enc = s => encodeURIComponent(s);                       // "|" diventa "%7C", lo spazio "%20"
const dec = s => decodeURIComponent(s.replace(/\+/g, ' '));   // Java codifica lo spazio come "+"
```

### 📐 **Esempi di Interazione:**

```
Carla scrive:            "ciao dal client Node.js"
Datagramma inviato:      MSG|9f1c...|2|Carla|ciao%20dal%20client%20Node.js
Gli altri vedono:        [Carla] ciao dal client Node.js

Bruno (Java) scrive:     "ciao Carla, qui Java: più + e | ok"
Datagramma inviato:      MSG|4b7e...|2|Bruno|ciao+Carla%2C+qui+Java%3A+pi%C3%B9+%2B+e+%7C+ok
Carla vede:              [Bruno] ciao Carla, qui Java: più + e | ok

Carla scrive:            "/quit"
Datagramma inviato:      LEAVE|9f1c...|4|Carla|
Gli altri vedono:        * Carla lascia la chat
```

---

## 🛠️ **PASSAGGI DA SEGUIRE**

### 📝 **STEP 1: Analisi e Progettazione (15-20 minuti)**

#### 1.1 Analizza il Problema
- Identifica gli **attori**: non c'è un server, tutte le istanze sono uguali (architettura peer-to-peer su gruppo)
- Identifica gli **eventi** a cui il programma reagisce:
  ```
  'listening' (socket pronto)  → join, opzioni, JOIN
  'line'      (riga da tastiera) → MSG oppure /quit
  'close'     (fine input)       → chiusura
  'message'   (datagramma)       → validazione e stampa
  SIGINT      (Ctrl+C)           → chiusura
  ```
- Pianifica la **gestione errori**: messaggi malformati, troppo lunghi, decodifica non valida, errori del socket

#### 1.2 Schema dell'Architettura
```
┌──────────────┐                              ┌──────────────┐
│ Istanza A    │──── datagramma al gruppo ───►│ Istanza B    │
│ (Node.js)    │      239.255.0.3:6020        │ (Java)       │
│              │◄─────────────────────────────│              │
│ - readline   │                              │ - thread     │
│ - 'message'  │           ┌──────────────┐   │   ricevitore │
└──────────────┘◄──────────│ Istanza C    │──►└──────────────┘
                           │ (Node.js)    │
                           └──────────────┘
        Ogni datagramma inviato al gruppo arriva a TUTTE le istanze,
        compresa quella che lo ha inviato (loopback).
```

#### 1.3 Differenze rispetto alla versione Java

| Aspetto | Java (`MulticastChat.java`) | Node.js (`multicast-chat.js`) |
|---|---|---|
| Ricezione | Thread dedicato bloccato in `receive()` | Evento `'message'` |
| Console | `BufferedReader.readLine()` nel thread principale | `readline`, eventi `'line'` e `'close'` |
| Join | `joinGroup(SocketAddress, NetworkInterface)` | `addMembership(gruppo, ipScheda)` dopo il bind |
| Riuso della porta | `setReuseAddress(true)` prima del bind | `createSocket({type: 'udp4', reuseAddr: true})` |
| Chiusura | `close()` sblocca `receive()`, poi `join()` del thread | Chiudere il socket **dopo** la callback dell'ultimo invio |

---

### ⚙️ **STEP 2: Apertura del Socket e Join (30-40 minuti)** — TODO 1, 2, 4

#### 2.1 Creazione del socket e gestori
```javascript
socket = dgram.createSocket({type: 'udp4', reuseAddr: true});
socket.on('error', err => { /* stampa, imposta process.exitCode = 1, chiudi */ });
socket.on('message', onMessage);
```

#### 2.2 Opzioni multicast nell'evento `'listening'`
Le opzioni multicast si possono impostare solo dopo il bind:

```javascript
socket.on('listening', () => {
    socket.addMembership(GROUP, iface);       // Il sistema invia l'IGMP Membership Report
    socket.setMulticastInterface(iface);      // Scheda di uscita
    socket.setMulticastTTL(1);                // Solo la rete locale
    socket.setMulticastLoopback(true);        // Copia anche alle istanze dello stesso PC
    console.log(`Chat su ${GROUP}:${port} come '${name}' (interfaccia ${iface}). /quit per uscire.`);
    send('JOIN', '');
    // TODO 3: console
});
process.once('SIGINT', close);
socket.bind(port);
```

#### 2.3 Checklist:
- [ ] Socket `udp4` con `reuseAddr: true` (più istanze sullo stesso PC)
- [ ] Join sul gruppo e sull'interfaccia scelta
- [ ] TTL 1 e loopback attivo
- [ ] Gestore `'error'` presente (un errore non gestito termina il processo)
- [ ] `JOIN` inviato all'avvio

---

### 📤 **STEP 3: Invio dei Messaggi (20-30 minuti)** — TODO 5

```javascript
function send(type, text, callback) {
    const buffer = Buffer.from(`${type}|${id}|${seq + 1}|${enc(name)}|${enc(text)}`, 'utf8');
    if (buffer.length > MAX_BYTES) return false;      // Lunghezza in BYTE, non in caratteri
    seq++;
    socket.send(buffer, port, GROUP, err => {
        // TODO: segnala l'errore (se non si sta chiudendo) e chiama callback, se presente
    });
    return true;
}
```

#### 3.1 Checklist:
- [ ] Il controllo della lunghezza usa i byte UTF-8 (`"è"` vale 2 byte)
- [ ] `seq` aumenta solo per i messaggi effettivamente inviati
- [ ] Il messaggio troppo lungo viene rifiutato localmente con un avviso
- [ ] La callback permette di sapere quando l'invio è completato (serve in STEP 5)

---

### 📥 **STEP 4: Ricezione e Validazione (40-50 minuti)** — TODO 6, 7

```javascript
function onMessage(data, rinfo) {
    if (data.length > MAX_BYTES) return;
    const f = data.toString('utf8').split('|');
    if (f.length !== 5 || !UUID_RE.test(f[1]) || !/^\d+$/.test(f[2])) return;   // Malformato
    let who, text;
    try { who = dec(f[3]); text = dec(f[4]); } catch (e) { return; }           // URIError
    if (f[1] === id) return;                                                     // Messaggio mio
    // TODO: confronto con lastSeq, poi stampa in base a f[0]
}
```

Regole per la sequenza di ogni istanza remota:

| Situazione | Azione |
|---|---|
| Primo messaggio dell'istanza | Memorizza `seq` |
| `seq` = ultima + 1 | Normale: memorizza e stampa |
| `seq` > ultima + 1 | Stampa `! persi N messaggi di <nome>`, poi memorizza e stampa |
| `seq` ≤ ultima | Duplicato o fuori ordine: ignora |
| `LEAVE` | Stampa e rimuovi l'istanza da `lastSeq` |

#### 4.1 Formato di stampa
```text
* Anna entra nella chat (192.168.1.20)
[Anna] ciao a tutti
! persi 2 messaggi di Anna
* Anna lascia la chat
```

#### 4.2 Checklist:
- [ ] Messaggi malformati, troppo lunghi o con codifica non valida scartati senza eccezioni
- [ ] Propri messaggi filtrati con l'**id**, non con il nome
- [ ] Perdite segnalate, duplicati ignorati
- [ ] L'indirizzo del mittente (`rinfo.address`) mostrato solo nel `JOIN`

---

### 🚪 **STEP 5: Console e Chiusura Ordinata (30-40 minuti)** — TODO 3, 8

#### 5.1 Lettura della console
```javascript
rl = readline.createInterface({input: process.stdin});
rl.on('line', line => {
    if (line === '/quit') { close(); return; }
    if (line.trim() === '') return;
    if (!send('MSG', line)) console.log(`! messaggio troppo lungo (max ${MAX_BYTES} byte)`);
});
rl.on('close', close);       // Fine dell'input: Ctrl+D (Linux/macOS), Ctrl+Z e Invio (Windows)
```

#### 5.2 Chiusura
`socket.send()` è **asincrono**: se chiudi il socket subito dopo averlo chiamato, il `LEAVE` può non partire. Chiudi quindi nella callback dell'invio:

```javascript
function close() {
    if (closing) return;                 // /quit, EOF e Ctrl+C possono arrivare insieme
    closing = true;
    rl.close();
    send('LEAVE', '', () => {
        try { socket.dropMembership(GROUP, iface); } catch (ignored) { }
        socket.close();
        console.log('Uscito dalla chat.');
    });
}
```

#### 5.3 Checklist:
- [ ] `/quit`, fine dell'input e Ctrl+C portano alla stessa chiusura
- [ ] La chiusura è **idempotente** (una seconda chiamata non fa nulla)
- [ ] `LEAVE` inviato prima della chiusura del socket
- [ ] Il processo termina da solo (nessun timer o socket rimasto aperto)
- [ ] Nessun messaggio ricevuto può chiudere l'istanza

---

### 🧪 **STEP 6: Testing e Debug (30 minuti)**

#### 6.1 Verifica della sintassi:
```bash
node --check multicast-chat.js
```

#### 6.2 Test funzionale sul solo PC:
```bash
export MULTICAST_IFACE=127.0.0.1                 # PowerShell: $env:MULTICAST_IFACE="127.0.0.1"
node multicast-chat.js Carla                     # Terminale 1
node multicast-chat.js Dario                     # Terminale 2
javac -encoding UTF-8 *.java && java MulticastChat Bruno   # Terminale 3 (versione Java completata)
```

Output atteso nel terminale di Dario, mentre Carla (Node.js) e Bruno (Java) scrivono e Carla esce:
```text
Chat su 239.255.0.3:6020 come 'Dario' (interfaccia 127.0.0.1). /quit per uscire.
* Carla entra nella chat (127.0.0.1)
* Bruno entra nella chat (127.0.0.1)
[Carla] ciao dal client Node.js
[Bruno] ciao Carla, qui Java: più + e | ok
[Carla] una riga con caffè, 50% di + e | barra
* Carla lascia la chat
Uscito dalla chat.
```

#### 6.3 Casi di Test da Verificare:

| Azione | Output Atteso | Verifica |
|-------|---------------|----------|
| Avvio di due istanze | Ognuna stampa `* <altro> entra nella chat` | ✅ JOIN |
| `ciao` in un'istanza | `[nome] ciao` nell'altra, nulla nella propria | ✅ Filtro propri messaggi |
| Due istanze con lo stesso nome | Restano distinte | ✅ Identità con UUID |
| `più + e \| 50%` | Testo identico negli altri terminali | ✅ Codifica |
| Riga di 1100 caratteri | `! messaggio troppo lungo` | ✅ Limite in byte |
| Chat Node.js ↔ Java | Messaggi visibili in entrambe le direzioni | ✅ Interoperabilità |
| `java MulticastSender 239.255.0.3 6020 1` (esempio 10.01) | Nessuna stampa, la chat continua | ✅ Messaggio malformato |
| `/quit` | `* nome lascia la chat` negli altri, processo terminato | ✅ Chiusura |
| Ctrl+D / Ctrl+Z | Come `/quit` | ✅ EOF |
| Tre istanze su **tre PC** (`MULTICAST_IFACE` = IP di ciascuno) | Tutti vedono tutti | ✅ Rete reale |

#### 6.4 Debug Checklist:
- [ ] `node --check` senza errori
- [ ] Nessuna eccezione non gestita con input malformati
- [ ] Il gruppo compare in `ip maddr show` (Windows: `netsh interface ipv4 show joins`) e sparisce all'uscita
- [ ] In Wireshark (`udp.port == 6020`) i datagrammi hanno destinazione `239.255.0.3` e TTL 1

---

## 📝 **DELIVERABLE RICHIESTI**

### 📁 File da Consegnare:
1. **`multicast-chat.js`** - Implementazione completa
2. **`RELAZIONE.md`** - Relazione tecnica (vedi template sotto)
3. **Screenshot** - Chat fra almeno tre istanze, di cui una Java
4. **Cattura** - File `.pcapng` con JOIN, alcuni MSG e un LEAVE

### 📖 Template Relazione (`RELAZIONE.md`):

```markdown
# Relazione: Chat Multicast in Node.js

## Dati Studente
- **Nome:** [Il tuo nome]
- **Cognome:** [Il tuo cognome]
- **Classe:** [La tua classe]
- **Data:** [Data di consegna]

## Descrizione dell'Applicazione
[Descrivi brevemente cosa fa l'applicazione e perché non serve un server]

## Configurazione delle Prove
- Gruppo e porta:
- Interfacce usate (MULTICAST_IFACE di ogni PC):
- Versioni di Node.js e Java:

## Protocollo di Comunicazione
[Formato dei messaggi, codifica dei campi, gestione di id e seq]

## Modello a Eventi
[Quali eventi gestisci e che cosa fa ciascun gestore; confronto con i thread della versione Java]

## Chiusura dell'Istanza
[Perché il socket va chiuso nella callback dell'invio di LEAVE]

## Problemi Riscontrati e Soluzioni
[Elenca eventuali difficoltà incontrate e come le hai risolte]

## Testing Effettuato
[Tabella dei casi di test con esito atteso e osservato]

## Screenshot e Cattura
[Inserisci screenshot e commenta la cattura Wireshark]

## Conclusioni
[Cosa hai imparato, limiti di UDP osservati, possibili miglioramenti]
```

---

## 🏆 **CRITERI DI VALUTAZIONE**

### 📊 Griglia di Valutazione (Totale: 100 punti)

| Criterio | Punti | Descrizione |
|----------|-------|-------------|
| **Socket e Multicast** | 20 | Bind, join, TTL, interfaccia e loopback corretti |
| **Protocollo e Interoperabilità** | 20 | Formato, codifica, identità; dialogo con la versione Java |
| **Ricezione e Validazione** | 20 | Filtro propri messaggi, sequenze, scarto dei messaggi malformati |
| **Chiusura e Risorse** | 15 | `/quit`, EOF, Ctrl+C; LEAVE inviato; processo che termina |
| **Qualità Codice** | 10 | Leggibilità, commenti, funzioni brevi, nessun blocco dell'event loop |
| **Testing** | 10 | Completezza dei test, prova su più PC, cattura |
| **Documentazione** | 5 | Relazione tecnica completa e chiara |

### 🎯 Livelli di Competenza:

- **90-100 punti:** ⭐⭐⭐⭐⭐ **Eccellente** - Implementazione completa, robusta e interoperabile
- **80-89 punti:** ⭐⭐⭐⭐ **Buono** - Funziona correttamente con piccole imperfezioni
- **70-79 punti:** ⭐⭐⭐ **Sufficiente** - Funzionalità base implementate
- **60-69 punti:** ⭐⭐ **Insufficiente** - Implementazione incompleta o con errori
- **< 60 punti:** ⭐ **Gravemente insufficiente** - Non funzionante

---

## 💡 **SUGGERIMENTI E TRUCCHI**

### 🔧 **Best Practices:**
- **Registra sempre il gestore `'error'`** del socket: senza, un errore termina il processo
- **Misura in byte** con `Buffer.from(testo, 'utf8').length`, mai con `testo.length`
- **Valida prima di decodificare** e tratta ogni eccezione di decodifica come messaggio malformato
- **Usa costanti** per gruppo, porta e limite di dimensione
- **Non bloccare l'event loop**: niente cicli di attesa, niente operazioni sincrone lunghe nei gestori

### 🚨 **Errori Comuni da Evitare:**
- ❌ Chiamare `addMembership` prima del bind: non c'è eccezione, ma il socket emette un evento `'error'` (`EINVAL` con Node.js 24) e non riceve nulla. Fai il join nell'evento `'listening'`
- ❌ Chiudere il socket subito dopo `send()`, perdendo il `LEAVE`
- ❌ Filtrare i propri messaggi con il nome invece che con l'id
- ❌ Decodificare con `decodeURIComponent` senza convertire prima i `+` (i messaggi Java mostrano `ciao+a+tutti`)
- ❌ Confondere `MULTICAST_IFACE` (IP della scheda) con il gruppo (`239.255.0.3`)
- ❌ Interpretare un comando ricevuto dalla rete (es. un testo `/quit`) come comando locale

### 🎯 **Estensioni Opzionali (Punti Bonus):**
- 👥 **Comando `/who`**: elenco dei partecipanti, ricavato dai JOIN e da un messaggio periodico `HELLO`
- 💤 **Rilevamento dei partecipanti silenziosi**: rimuovili se non inviano nulla per 60 s
- 🏠 **Stanze**: comando `/join nome-stanza` che usa gruppi diversi (es. `239.255.0.30`–`239.255.0.39`)
- 🔐 **Integrità**: firma HMAC dei messaggi con una chiave condivisa (`crypto.createHmac`)
- 🖥️ **Interfaccia web**: un server HTTP locale che mostra la chat nel browser

---

## 📚 **RISORSE UTILI**

### 📖 **Documentazione Node.js:**
- [UDP / datagram sockets (`node:dgram`)](https://nodejs.org/api/dgram.html)
- [Readline (`node:readline`)](https://nodejs.org/api/readline.html)
- [`crypto.randomUUID()`](https://nodejs.org/api/crypto.html#cryptorandomuuidoptions)
- [`encodeURIComponent`](https://developer.mozilla.org/it/docs/Web/JavaScript/Reference/Global_Objects/encodeURIComponent)

### 🔍 **Comandi Debug Utili:**
```bash
# Gruppi a cui il PC ha aderito (Linux)
ip maddr show

# Socket UDP sulla porta della chat
ss -uanp 'sport = :6020'

# Traffico della chat (Linux; su Windows usa Wireshark con filtro udp.port == 6020)
sudo tcpdump -i any -n -A udp port 6020
```

### 💬 **FAQ Comuni:**

**Q: Le due istanze sullo stesso PC non si vedono.**  
A: Controlla che `MULTICAST_IFACE` sia uguale in entrambi i terminali (per le prove locali `127.0.0.1`) e che il socket sia creato con `reuseAddr: true`.

**Q: Fra due PC non arriva nulla, sullo stesso PC sì.**  
A: Ogni PC deve usare come `MULTICAST_IFACE` il proprio IP sulla LAN. Verifica il firewall (su Windows consenti Node.js sulle reti private), che non sia attiva una VPN e che la rete Wi-Fi non isoli i client.

**Q: I messaggi della versione Java mostrano `+` al posto degli spazi.**  
A: Java codifica lo spazio come `+`: converti i `+` in spazi prima di `decodeURIComponent`, come fa la funzione `dec()` dello scheletro.

**Q: Dopo `/quit` il programma non termina.**  
A: Qualcosa è rimasto aperto: il socket, l'interfaccia `readline` o un timer. Controlla che `close()` li chiuda tutti.

**Q: Perché non serve un thread per ricevere?**  
A: In Node.js le operazioni di rete sono asincrone: il sistema notifica l'arrivo di un datagramma con l'evento `'message'`, mentre la stessa coda di eventi gestisce anche le righe della console.

---

## ⏰ **SCADENZE E MODALITÀ DI CONSEGNA**

### 📅 **Timeline:**
- **Assegnazione:** [Data di oggi]
- **Consegna:** [Data + 1 settimana]
- **Presentazione:** [Data + 10 giorni]

### 📤 **Modalità Consegna:**
1. **Codice:** Repository Git o archivio ZIP
2. **Relazione:** File PDF o Markdown
3. **Screenshot e cattura:** Immagini e file `.pcapng`
4. **Video (opzionale):** Demo di 2-3 minuti con almeno due PC

---

## 🎉 **CONCLUSIONI**

Questa esercitazione mostra che una chat non ha bisogno di un server: il multicast consegna ogni messaggio a tutte le istanze del gruppo. Il prezzo è quello di UDP: nessuna garanzia di consegna, nessun ordine, nessuna autenticazione. Per questo il protocollo deve contenere identità e numeri di sequenza. Realizzarla in Node.js permette di confrontare due modi di gestire la concorrenza: i thread della versione Java e gli eventi di Node.js.

**Buon lavoro! 🚀**

---

*Esercitazione creata per il corso di Sistemi e Reti 3 - ITCS Cannizzaro di Rho*  
*Anno Scolastico 2026/27*

[Versione Java dell'esercizio](README.md) · [Indice esercizi](../README.md) · [Indice del modulo](../../README.md)
