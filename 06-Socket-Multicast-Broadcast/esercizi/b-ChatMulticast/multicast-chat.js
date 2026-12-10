/**
 * Nome dell'Esempio: Esercizio b (versione Node.js) - chat multicast (SCHELETRO DA COMPLETARE)
 * Guida di Riferimento: 10-Socket-Multicast-Java.md, README_nodejs.md di questa cartella
 *
 * Obiettivo: Chat senza server sul gruppo 239.255.0.3:6020, con lo STESSO protocollo della
 * versione Java (MulticastChat.java): le due versioni devono poter chattare fra loro.
 *
 * Spiegazione (cosa devi implementare, vedi README_nodejs.md):
 * 1. start(): bind, join del gruppo, opzioni multicast, invio di JOIN, lettura della console.
 * 2. send(): costruzione di TIPO|id|seq|nome|testo e invio al gruppo.
 * 3. onMessage(): validazione, filtro dei propri messaggi, controllo della sequenza, stampa.
 * 4. close(): invio di LEAVE e, solo dopo la conferma dell'invio, leave e chiusura del socket.
 * enc()/dec(), la validazione dell'UUID e la scelta dell'interfaccia sono già pronte.
 *
 * Avvio (dopo aver completato i TODO): node multicast-chat.js Anna
 * Prima del completamento il programma termina con "TODO: ...".
 *
 * Output atteso a esercizio completato (istanza di Dario, mentre Carla usa questa versione
 * e Bruno la versione Java):
 *   Chat su 239.255.0.3:6020 come 'Dario' (interfaccia 192.168.1.20). /quit per uscire.
 *   * Carla entra nella chat (192.168.1.21)
 *   * Bruno entra nella chat (192.168.1.22)
 *   [Carla] ciao dal client Node.js
 *   [Bruno] ciao Carla, qui Java: più + e | ok
 *   * Carla lascia la chat
 *
 * @author Socket Programming Course
 * @version 1.0
 */
'use strict';
const dgram = require('node:dgram');
const readline = require('node:readline');
const crypto = require('node:crypto');
const ms = require('./multicast-support');

const GROUP = '239.255.0.3';
const MAX_BYTES = 1024;
// Forma testuale di un UUID: 8-4-4-4-12 cifre esadecimali.
const UUID_RE = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;

const name = process.argv[2] ?? process.env.USER ?? process.env.USERNAME ?? 'anonimo';
const port = ms.integer(process.argv[3], 6020, 1, 65535, 'Porta');

// Identità dell'istanza: distingue utenti con lo stesso nome e permette di filtrare i propri messaggi.
const id = crypto.randomUUID();
let seq = 0;                      // Numero di sequenza dei messaggi inviati
const lastSeq = new Map();        // id istanza remota -> ultima seq vista
let closing = false;              // Diventa true all'inizio della chiusura

// Codifica compatibile con URLEncoder/URLDecoder di Java:
// - Java codifica lo spazio come "+", encodeURIComponent come "%20": Java decodifica entrambi;
// - decodeURIComponent NON trasforma "+" in spazio: va fatto prima (un "+" vero arriva come "%2B").
// decodeURIComponent lancia URIError su sequenze non valide: trattalo come messaggio malformato.
const enc = s => encodeURIComponent(s);
const dec = s => decodeURIComponent(s.replace(/\+/g, ' '));

let socket;       // dgram.Socket, creato in start()
let rl;           // readline.Interface sulla console
let iface;        // IPv4 della scheda scelta

/** Invia TIPO|id|seq|nome|testo; restituisce false se supera MAX_BYTES. callback facoltativa a invio completato. */
function send(type, text, callback) {
    // TODO 5: costruisci il payload con seq + 1, enc(name) ed enc(text); controlla la lunghezza
    //         IN BYTE (Buffer.from(..., 'utf8').length); se va bene incrementa seq e chiama
    //         socket.send(buffer, port, GROUP, err => { ...; if (callback) callback(); }).
    throw new Error('TODO: implementa send()');
}

/** Gestisce un datagramma ricevuto (evento 'message'). */
function onMessage(data, rinfo) {
    // TODO 6: scarta i messaggi oltre MAX_BYTES; dividi in campi con split('|');
    //         scarta se i campi non sono 5, l'id non rispetta UUID_RE, seq non è un intero,
    //         oppure dec() lancia un'eccezione.
    // TODO 7: ignora i messaggi con il tuo id; confronta seq con lastSeq
    //         (duplicato o fuori ordine -> ignora; buco -> "! persi N messaggi di <nome>");
    //         stampa JOIN / MSG / LEAVE come indicato nel README.
    throw new Error('TODO: implementa onMessage()');
}

/** Chiusura ordinata e idempotente (può essere chiamata da /quit, EOF o Ctrl+C). */
function close() {
    // TODO 8: se closing è già true esci; altrimenti closing = true, chiudi readline,
    //         invia LEAVE e SOLO nella callback dell'invio: dropMembership, socket.close().
    throw new Error('TODO: implementa close()');
}

function start() {
    // TODO 1: socket = dgram.createSocket({type: 'udp4', reuseAddr: true});
    //         registra i gestori 'error' e 'message' (onMessage).
    // TODO 2: nell'evento 'listening': addMembership(GROUP, iface), setMulticastInterface(iface),
    //         setMulticastTTL(1), setMulticastLoopback(true); stampa la riga di benvenuto; invia JOIN.
    // TODO 3: rl = readline.createInterface({input: process.stdin});
    //         'line': "/quit" -> close(); riga vuota -> ignora; altrimenti send('MSG', riga).
    //         'close' (fine dell'input, Ctrl+D / Ctrl+Z) -> close().
    // TODO 4: process.once('SIGINT', close); socket.bind(port).
    throw new Error('TODO: implementa start() seguendo README_nodejs.md');
}

ms.chooseInterface()
    .then(selected => { iface = selected; start(); })
    .catch(err => { console.error(err.message); process.exitCode = 1; });
