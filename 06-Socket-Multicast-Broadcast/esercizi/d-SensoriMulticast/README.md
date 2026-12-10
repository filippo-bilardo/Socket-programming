# d — Sensori multicast: perdite, duplicati e statistiche

🎯 **Obiettivo:** realizzare un **Subscriber** che riceve le letture di più sensori pubblicate sul gruppo `239.255.0.4:6030`, rileva perdite, duplicati e riavvii grazie ai numeri di sequenza, e stampa statistiche periodiche. È il modello di molti sistemi reali (telemetria, quotazioni di borsa, IoT), in cui un mittente pubblica e un numero qualsiasi di ricevitori ascolta.

📚 **Guide di riferimento:** [10 — Socket multicast in Java](../../10-Socket-Multicast-Java.md); per i thread e le strutture concorrenti, [modulo 04](../../../04-Multithread/README.md).

## Materiale fornito

- [Publisher.java](Publisher.java): simulatore di sensore **completo**. Pubblica una lettura per intervallo e può simulare perdite e duplicati.
- [MulticastSupport.java](MulticastSupport.java): utility per gruppo, interfaccia e join.

```bash
javac -encoding UTF-8 *.java
java Publisher aula12                     # una lettura al secondo, fino a Ctrl+C
java Publisher lab3 500 10 5 40           # ogni 500 ms, 10% perdite, 5% duplicati, 40 letture
```

## Protocollo

```text
SENSORE|id|avvio|seq|timestamp-ms|valore
SENSORE|lab3|5f3a9c01|17|1796849059486|21.4
```

| Campo | Significato |
|---|---|
| `id` | Nome del sensore (lettere, cifre, `_`, `-`) |
| `avvio` | Numero casuale esadecimale scelto all'avvio del Publisher: se cambia, il sensore è stato riavviato |
| `seq` | 1, 2, 3, … per ogni lettura, **anche per quelle perse** |
| `timestamp-ms` | Ora del mittente in millisecondi (solo informativa) |
| `valore` | Temperatura in °C con il punto decimale |

## Requisiti del Subscriber

1. Aderisce al gruppo con `MulticastSupport.receiver(...)`; più Subscriber devono poter girare insieme.
2. Per ogni sensore (`id`) mantiene: avvio corrente, ultima `seq`, letture ricevute, perse, duplicate/fuori ordine, minimo, media, massimo, ultimo valore.
3. **Perdite:** se arriva `seq` > ultima + 1, le `seq` mancanti sono perse → `PERSI 2 da lab3 (seq 5-6)`.
4. **Duplicati / fuori ordine:** se arriva `seq` ≤ ultima, la lettura non entra nelle statistiche → `DUPLICATO/FUORI ORDINE lab3 seq 9`.
5. **Riavvio:** se `avvio` cambia, azzera le statistiche del sensore → `RIAVVIO sensore aula12 (avvio 01ae43a6 -> 2e09b22a)`.
6. **Ingresso in ritardo:** la prima lettura ricevuta di un sensore è il punto di partenza; le `seq` precedenti non contano come perse.
7. **Validazione:** i messaggi malformati (campi mancanti, numeri non validi, oltre 1024 byte) vengono scartati con un avviso, senza fermare il programma. Leggi `valore` con `Double.parseDouble` (usa sempre il punto).
8. **Riepilogo ogni 10 s** e alla chiusura (`--- RIEPILOGO ---`), con la percentuale di perdita = perse / (ricevute + perse).
9. Il riepilogo viene stampato da un thread diverso da quello che riceve (per esempio un `ScheduledExecutorService`): proteggi le statistiche condivise.
10. Argomento facoltativo: durata in secondi della prova; allo scadere il programma chiude il socket, stampa il riepilogo e termina.

## Output atteso

Con un Subscriber avviato per 9 s, `java Publisher lab3 300 15 10 20` e due avvii consecutivi di `java Publisher aula12 400 0 0 ...` (estratto; con perdite casuali i numeri cambiano a ogni esecuzione):

```text
IN ASCOLTO su 239.255.0.4:6030 interfaccia=lo
aula12 seq 1: 18.0 °C
lab3 seq 2: 18.6 °C
...
PERSI 2 da lab3 (seq 5-6)
lab3 seq 7: 19.1 °C
...
RIAVVIO sensore aula12 (avvio 01ae43a6 -> 2e09b22a)
aula12 seq 1: 19.4 °C
...
--- RIEPILOGO ---
aula12   ricevuti=3 persi=0 (0.0%) duplicati=0 min=19.2 media=19.3 max=19.4 ultimo=19.4
lab3     ricevuti=16 persi=3 (15.8%) duplicati=0 min=18.6 media=19.4 max=20.2 ultimo=20.2
```

Nota: in questo esempio il Publisher `lab3` aveva saltato anche la `seq` 1, ma il Subscriber non può saperlo, perché la prima lettura ricevuta (seq 2) è il punto di partenza (requisito 6).

## Prove da documentare

| # | Prova | Esito atteso |
|---|---|---|
| 1 | Un Publisher senza perdite, 20 letture | ricevuti=20, persi=0 |
| 2 | Perdita simulata 20% | Le `seq` "SALTATO" del Publisher coincidono con i `PERSI` del Subscriber |
| 3 | Duplicati simulati 30% | I duplicati vengono contati e non alterano media e conteggio |
| 4 | Due Publisher con id diversi | Statistiche separate |
| 5 | Riavvio di un Publisher con lo stesso id | `RIAVVIO` e statistiche azzerate |
| 6 | Subscriber avviato dopo il Publisher | Nessuna perdita fittizia per le letture precedenti |
| 7 | Due Subscriber insieme, anche su PC diversi | Ricevono le stesse letture |
| 8 | Datagramma malformato (es. con `MulticastSender` dell'esempio 10.01 su `239.255.0.4 6030`) | Scartato con avviso |

## Estensioni
- Rileva i sensori **silenziosi**: se un sensore non invia da più di 5 intervalli, segnalalo come `OFFLINE`.
- Aggiungi una soglia di allarme: se il valore supera i 26 °C, stampa un `ALLARME` (una sola volta finché il valore non rientra).
- Scrivi il Subscriber anche in Node.js e confronta il codice.

[Indice esercizi](../README.md) · [Indice del modulo](../../README.md)
