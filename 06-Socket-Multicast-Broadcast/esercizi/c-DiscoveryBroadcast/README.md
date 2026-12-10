# c — Discovery broadcast con risposta unicast

🎯 **Obiettivo:** progettare e realizzare uno **scanner** e un **responder** che si trovano sulla rete locale con una richiesta broadcast e risposte unicast. Lo scanner deve trovare solo i responder della tua applicazione, entro una finestra di tempo fissa.

📚 **Guida di riferimento:** [12 — Discovery di servizi su UDP](../../12-Discovery-Servizi.md), sezione "Schema attivo".

## Requisiti

1. **Porta condivisa** 6200, configurabile su scanner e responder.
2. **Richiesta** `DISCOVER|<uuid>`: l'UUID è generato a ogni scansione.
3. **Risposta** `DEVICE|<uuid>|<nome-host>|<sistema-operativo>`, inviata in **unicast** all'indirizzo e porta sorgente della richiesta; nome e sistema operativo codificati con `URLEncoder`.
4. Il responder **ignora** in silenzio le richieste malformate (formato errato, UUID non valido, oltre 1400 byte).
5. **Destinazione dello scanner**: un indirizzo di broadcast oppure un CIDR da cui calcolare il broadcast diretto (bit host a 1), **senza supporre /24**. Prefissi validi 0..30.
6. **Finestra di ricezione di 2 s complessivi**: ogni `receive()` usa solo il tempo residuo. Risposte estranee o malformate non devono allungare la scansione.
7. Lo scanner accetta solo risposte con **lo stesso UUID** e provenienti dalla porta del servizio.
8. **Deduplicazione** per IP; per ogni dispositivo stampa il tempo trascorso dall'invio della richiesta.
9. Chiusura di tutti i socket anche in caso di errore; Ctrl+C termina il responder in modo ordinato.

## Confronto con l'esempio

Dopo aver scritto la tua versione, confrontala con [NetworkDiscoveryBroadcast.java](../../esempi/12.01-discovery/NetworkDiscoveryBroadcast.java), che usa lo stesso protocollo e la stessa porta: il tuo scanner deve trovare il responder dell'esempio e viceversa.

```bash
cd ../../esempi/12.01-discovery
javac -encoding UTF-8 *.java
java NetworkDiscoveryBroadcast respond             # terminale 1
java NetworkDiscoveryBroadcast scan 127.0.0.1      # terminale 2: verifica del protocollo in unicast
```

Output atteso dello scanner sul solo PC (nome e tempo dipendono dal PC):
```text
TROVATO 127.0.0.1 nome=pc-lab-01 os=Linux risposta_ms=4
TOTALE 1
```

Poi ripeti in laboratorio con i responder avviati sui PC concordati e lo scanner su `<rete>/<prefisso>` della LAN.

## Prove da documentare

| # | Prova | Esito atteso |
|---|---|---|
| 1 | Nessun responder attivo | `TOTALE 0` dopo circa 2 s |
| 2 | Responder su 2–3 PC, scan del CIDR della LAN | Tutti trovati, ognuno una sola volta |
| 3 | Calcolo del broadcast per `/24`, `/25`, `/22` (senza inviare: stampalo) | Valori corretti, es. `10.20.30.40/22` → `10.20.31.255` |
| 4 | Risposta con UUID errato (inviata a mano con un piccolo programma) | Scartata |
| 5 | Datagrammi estranei inviati di continuo allo scanner durante la scansione | La scansione termina comunque dopo circa 2 s |
| 6 | Cattura con Wireshark (`udp.port == 6200`) | Una richiesta in broadcast, risposte in unicast |
| 7 | Scanner e responder sulla porta sbagliata | Nessun dispositivo trovato |

Nella relazione distingui ciò che hai **osservato** da ciò che il protocollo **non può dimostrare**: un PC che non risponde non è necessariamente spento.

## Estensione
Confronta questo schema con gli annunci multicast di [ServiceDiscoveryMulticast](../../esempi/12.01-discovery/ServiceDiscoveryMulticast.java): avvia il discoverer, ferma l'announcer e verifica che la voce scada tra 15 e 16 s dopo l'ultimo annuncio. Spiega in quali situazioni preferiresti ciascuno dei due schemi.

[Indice esercizi](../README.md) · [Esercizio successivo: sensori](../d-SensoriMulticast/README.md)
