# b — Chat multicast senza server

🎯 **Obiettivo:** realizzare una chat in cui **non esiste un server**: ogni partecipante invia i propri messaggi al gruppo `239.255.0.3:6020` e riceve quelli degli altri. Ogni istanza ha un thread che legge la tastiera e uno che riceve dalla rete.

📚 **Guide di riferimento:** [10 — Socket multicast in Java](../../10-Socket-Multicast-Java.md); per i thread, [modulo 04](../../../04-Multithread/README.md).

> 🟨 È disponibile anche la **[versione Node.js](README_nodejs.md)** di questo esercizio, con lo stesso protocollo: le chat Java e Node.js possono dialogare fra loro.

## Materiale fornito
- [MulticastChat.java](MulticastChat.java): **scheletro** con i campi, il `main` e i metodi `run`, `send`, `receiveLoop`, `close` da completare (cerca i commenti `TODO 1`…`TODO 8`). Prima del completamento termina con `UnsupportedOperationException: TODO ...`.
- [MulticastSupport.java](MulticastSupport.java): utility già pronta per gruppo, interfaccia e join.

## Protocollo

Ogni messaggio è un datagramma UTF-8 di al massimo **1024 byte**, con 5 campi separati da `|`:

```text
TIPO|id-istanza|seq|nome|testo
```

| Campo | Contenuto |
|---|---|
| `TIPO` | `JOIN` (ingresso), `MSG` (messaggio), `LEAVE` (uscita) |
| `id-istanza` | UUID casuale generato all'avvio: distingue due utenti con lo stesso nome e permette di riconoscere i propri messaggi |
| `seq` | Numero progressivo dei messaggi inviati da questa istanza (1, 2, 3, …) |
| `nome` | Nome visualizzato, codificato con `URLEncoder` (UTF-8) |
| `testo` | Testo del messaggio, codificato con `URLEncoder`; vuoto per `JOIN` e `LEAVE` |

Esempio: `MSG|2b1c…e9|4|Anna|una+riga+con+caff%C3%A8+e+%7C+barra`

La codifica dei campi permette di scrivere qualunque carattere, compreso `|`, senza rompere il formato.

## Requisiti

1. **Apertura** (`run`): gruppo, interfaccia e socket con `MulticastSupport`; TTL 1.
2. **Ricezione concorrente** (`receiveLoop`): un thread dedicato riceve i datagrammi finché la chat non viene chiusa.
3. **Validazione**: scarta i messaggi troppo lunghi o malformati (numero di campi, `seq` non numerica, UUID non valido, tipo sconosciuto) senza terminare.
4. **Propri messaggi**: il loopback multicast è attivo, quindi ogni istanza riceve anche i propri invii. Riconoscili con l'**id dell'istanza**, non con il nome.
5. **Sequenze**: per ogni istanza remota ricorda l'ultima `seq`. Se ne mancano, stampa `! persi N messaggi di <nome>`; ignora duplicati e messaggi fuori ordine.
6. **Visualizzazione**:
   ```text
   * Anna entra nella chat (192.168.1.20)
   [Anna] ciao a tutti
   * Anna lascia la chat
   ```
7. **Uscita locale**: `/quit` o la fine dell'input (Ctrl+D su Linux/macOS, Ctrl+Z e Invio su Windows) chiudono **solo questa istanza**, dopo aver inviato `LEAVE`. Nessun messaggio può chiudere le istanze degli altri.
8. **Chiusura ordinata** (`close`): imposta `closing = true`, lascia il gruppo, chiudi il socket (questo sblocca `receive()`), attendi il thread ricevitore con `join(1000)`. Una `SocketException` durante la chiusura è normale e non va segnalata come errore.
9. Nessun ciclo di attesa attiva (busy loop): il thread ricevitore resta bloccato in `receive()`.

## Compilazione e prove

```bash
javac -encoding UTF-8 *.java
java MulticastChat Anna        # terminale 1
java MulticastChat Bruno       # terminale 2
```

Output atteso nel terminale di Bruno, mentre Anna scrive due righe ed esce (prova sul solo PC):
```text
Chat su 239.255.0.3:6020 come 'Bruno' (interfaccia lo). /quit per uscire.
* Anna entra nella chat (127.0.0.1)
[Anna] ciao a tutti
[Anna] una riga con caffè e | barra
* Anna lascia la chat
```

| # | Prova | Esito atteso |
|---|---|---|
| 1 | Due istanze sullo stesso PC | Ognuna vede i messaggi dell'altra e non i propri |
| 2 | Due istanze con lo **stesso nome** | Restano distinte grazie all'id |
| 3 | Messaggi con accenti, emoji e il carattere `|` | Visualizzati correttamente |
| 4 | Messaggio oltre 1024 byte | Rifiutato localmente con un avviso |
| 5 | `/quit` di un utente | L'altro vede "lascia la chat" e continua |
| 6 | Fine dell'input (Ctrl+D / Ctrl+Z) | Stessa uscita ordinata di `/quit` |
| 7 | Datagramma malformato inviato con `MulticastSender` dell'esempio 10.01 sulla porta 6020 | Scartato, la chat continua |
| 8 | Tre istanze su **tre PC** | Tutti vedono tutti |

## Valutazione
Protocollo e identità 30% · ricezione concorrente e sequenze 25% · uscita e gestione delle risorse 25% · prove e documentazione 20%.

[Indice esercizi](../README.md) · [Esercizio successivo: discovery](../c-DiscoveryBroadcast/README.md)
