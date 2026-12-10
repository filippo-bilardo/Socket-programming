/**
 * Nome dell'Esempio: Mittente broadcast Node.js
 * Guida di Riferimento: 11-Broadcast-Networking.md
 *
 * Obiettivo: Stesso protocollo e stessi parametri di BroadcastSender.java.
 *
 * Spiegazione:
 * 1. In Node.js setBroadcast(true) è obbligatorio e va chiamato dopo il bind:
 *    senza, l'invio a un indirizzo di broadcast fallisce con EACCES.
 * 2. Un CIDR (es. 192.168.1.20/24) viene convertito nel broadcast diretto.
 *
 * Avvio (destinazione, porta, numero messaggi 0=infiniti, intervallo ms):
 *   node broadcast-sender.js 192.168.1.20/24 6100 3 1000
 *
 * Output atteso:
 *   INVIO broadcast a 192.168.1.255:6100
 *   INVIATO BROADCAST|1|1796849054779
 *   ...
 *
 * @author Socket Programming Course
 * @version 1.0
 */
'use strict';
const dgram = require('node:dgram');
const net = require('node:net');

function integer(text, fallback, min, max, name) {
    const value = Number(text ?? fallback);
    if (!Number.isInteger(value) || value < min || value > max) throw new Error(`${name}: ${min}..${max}`);
    return value;
}

// Broadcast diretto di "ip/prefisso": bit host a 1. ">>> 0" mantiene il numero senza segno.
function directedBroadcast(cidr) {
    const [ip, p] = cidr.split('/');
    const prefix = Number(p);
    if (!net.isIPv4(ip) || !Number.isInteger(prefix) || prefix < 0 || prefix > 30) throw new Error('Richiesto IPv4/prefisso 0..30');
    const value = ip.split('.').reduce((acc, o) => ((acc << 8) | Number(o)) >>> 0, 0);
    const mask = prefix === 0 ? 0 : (0xffffffff << (32 - prefix)) >>> 0;
    const bc = (value | (~mask >>> 0)) >>> 0;
    return [bc >>> 24, (bc >>> 16) & 255, (bc >>> 8) & 255, bc & 255].join('.');
}

const a = process.argv.slice(2);
const target = a[0] ?? '255.255.255.255';
const destination = target.includes('/') ? directedBroadcast(target) : target;
if (!net.isIPv4(destination)) throw new Error('Il broadcast esiste solo in IPv4');
const port = integer(a[1], 6100, 1, 65535, 'Porta');
const count = integer(a[2], 3, 0, 1e9, 'Conteggio');
const interval = integer(a[3], 1000, 1, 3600000, 'Intervallo');

const socket = dgram.createSocket('udp4');
let sent = 0;
let timer;
const close = () => { clearTimeout(timer); socket.close(); };
socket.on('error', err => { console.error(err.message); process.exitCode = 1; close(); });
process.once('SIGINT', close);

socket.bind(0, () => {
    socket.setBroadcast(true);                   // Obbligatorio in Node.js, dopo il bind
    console.log(`INVIO broadcast a ${destination}:${port}`);
    const sendNext = () => {
        sent++;
        const text = `BROADCAST|${sent}|${Date.now()}`;
        socket.send(Buffer.from(text, 'utf8'), port, destination, err => {
            if (err) { console.error(err.message); process.exitCode = 1; close(); return; }
            console.log('INVIATO ' + text);
            if (count > 0 && sent >= count) close(); else timer = setTimeout(sendNext, interval);
        });
    };
    sendNext();
});
