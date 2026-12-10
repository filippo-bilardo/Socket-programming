# a — Un mittente e più ricevitori multicast

🎯 **Obiettivo:** realizzare un mittente che invia un messaggio di testo al gruppo `239.255.0.10:6010` e un ricevitore che aderisce al gruppo, stampa i messaggi e termina con `bye`. Due o più ricevitori devono funzionare contemporaneamente, anche sullo stesso PC.

📚 **Guida di riferimento:** [10 — Socket multicast in Java](../../10-Socket-Multicast-Java.md)

## Requisiti

**Mittente** (`Sender`)
1. Riceve da riga di comando il messaggio e, facoltativi, porta e gruppo.
2. Converte il testo in byte UTF-8 e rifiuta i messaggi oltre **1024 byte** (la lunghezza è in byte: "è" ne occupa 2).
3. Sceglie l'interfaccia di uscita (`MulticastSupport.networkInterface()`), imposta **TTL 1** e invia un solo datagramma. **Non** aderisce al gruppo.

**Ricevitore** (`Receiver`)
1. Crea il socket con `SO_REUSEADDR` prima del bind, così più ricevitori condividono la porta.
2. Aderisce al gruppo con `joinGroup(SocketAddress, NetworkInterface)`.
3. Per ogni datagramma stampa `[ip-mittente] testo`, decodificando solo i byte ricevuti.
4. Ripristina la capacità del pacchetto (`setLength`) prima di ogni ricezione: un messaggio lungo dopo uno corto non deve essere troncato.
5. Scarta (con un avviso) i messaggi oltre 1024 byte, usando un buffer di 1025 byte.
6. Con il messaggio `bye` termina, lasciando il gruppo con `leaveGroup` in un blocco `finally`.

## Soluzione di riferimento

[Sender.java](Sender.java), [Receiver.java](Receiver.java) e [MulticastSupport.java](MulticastSupport.java) sono una soluzione minima: **scrivi prima la tua versione**, poi confrontala.

```bash
javac -encoding UTF-8 *.java
java Receiver                 # terminale 1
java Receiver                 # terminale 2
java Sender "a"               # terminale 3
java Sender "Un messaggio più lungo, con caffè"
java Sender bye
```

Output atteso di ciascun ricevitore (prova sul solo PC con `MULTICAST_IFACE=127.0.0.1`):
```text
PRONTO 239.255.0.10:6010 interfaccia=lo
[127.0.0.1] a
[127.0.0.1] Un messaggio più lungo, con caffè
[127.0.0.1] bye
FINE: lasciato il gruppo 239.255.0.10
```
Il mittente stampa `INVIATO 1 byte ...`, `INVIATO 35 byte ...`, `INVIATO 3 byte ...`. Un messaggio di 1025 byte viene rifiutato dal mittente con `IllegalArgumentException`.

## Prove da documentare

| # | Prova | Esito atteso |
|---|---|---|
| 1 | Due ricevitori sullo stesso PC, messaggi `a`, lungo, `bye` | Entrambi stampano i tre messaggi completi e terminano |
| 2 | Messaggio corto seguito da uno lungo | Il secondo non è troncato |
| 3 | Mittente e ricevitore su **due PC**, ciascuno con il proprio `MULTICAST_IFACE` | Ricezione come nella prova 1 |
| 4 | Ricevitore sulla porta 6010, mittente sulla 6011 | Nessun messaggio (porta diversa) |
| 5 | Ricevitore sul gruppo `239.255.0.10`, mittente su `239.255.0.11` | Nessun messaggio (gruppo diverso) |
| 6 | Durante la prova, `ip maddr show` (o `netsh interface ipv4 show joins`) | Il gruppo compare sull'interfaccia scelta e sparisce dopo `bye` |
| 7 | Incrocio con Node.js: `node ../../esempi/10.02-multicast-js/multicast-receiver.js 239.255.0.10 6010` | Il ricevitore Node.js riceve i messaggi del tuo `Sender` |

⚠️ Non confondere il gruppo (`239.255.0.10`) con l'indirizzo della scheda (`MULTICAST_IFACE`) né con `127.0.0.1`.

## Estensioni
- Fai inviare al mittente più righe lette da tastiera, finché l'utente non scrive `bye`.
- Aggiungi un timeout al ricevitore: dopo 30 s senza messaggi termina stampando quanti ne ha ricevuti.

[Indice esercizi](../README.md) · [Esercizio successivo: chat](../b-ChatMulticast/README.md)
