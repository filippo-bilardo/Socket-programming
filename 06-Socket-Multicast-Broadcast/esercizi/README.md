# Esercizi — Multicast e broadcast

Prima di iniziare leggi le guide [09](../09-Concetti-Multicast.md), [10](../10-Socket-Multicast-Java.md), [11](../11-Broadcast-Networking.md) e [12](../12-Discovery-Servizi.md), e prova gli [esempi](../esempi/README.md).

| Esercizio | Obiettivo | Materiale fornito | Difficoltà |
|---|---|---|---|
| [a — Un mittente, più ricevitori](a-UDPMulticast/README.md) | Join, interfaccia, lunghezza in byte, più ricevitori | Soluzione di riferimento | Facile |
| [b — Chat multicast](b-ChatMulticast/README.md) ([versione Node.js](b-ChatMulticast/README_nodejs.md)) | Protocollo, identità dell'istanza, thread ricevitore o eventi, uscita locale | Scheletri con TODO (Java e Node.js) | Intermedio |
| [c — Discovery broadcast](c-DiscoveryBroadcast/README.md) | Nonce, scadenza unica, risposte unicast, calcolo del broadcast | Traccia; esempio completo per il confronto | Intermedio |
| [d — Sensori multicast](d-SensoriMulticast/README.md) | Numeri di sequenza, perdite, duplicati, riavvii, statistiche | Publisher completo; Subscriber da scrivere | Avanzato |

## Regole comuni
- Usa **gruppi e porte indicati** nelle tracce (tutti in `239.255.0.0/16`, TTL 1).
- Registra sempre **gruppo, porta, interfaccia e TTL**; con più schede imposta `MULTICAST_IFACE`.
- Fai le prove **prima sul solo PC** (`MULTICAST_IFACE=127.0.0.1`), **poi fra due PC** della rete del laboratorio: solo la seconda prova dimostra il funzionamento in rete.
- Invia a ritmo limitato e solo sulla rete del laboratorio.

## Consegna
Per ogni esercizio consegna:
1. i sorgenti, compilabili con `javac -encoding UTF-8 *.java`;
2. la specifica del protocollo (formato dei messaggi, limiti, comportamento in caso di errore);
3. i comandi usati e l'output **reale** delle tue esecuzioni (non copiare gli output d'esempio delle tracce);
4. una tabella delle prove con esito atteso, esito osservato e spiegazione delle differenze (perdite, timeout, firewall).

[Indice del modulo](../README.md) · [Esempi](../esempi/README.md)
