/**
 * Nome dell'Esempio: Ricevitore broadcast Node.js
 * Guida di Riferimento: 11-Broadcast-Networking.md
 *
 * Obiettivo: Stesso comportamento di BroadcastReceiver.java: bind su 0.0.0.0 e stampa
 * di mittente e contenuto. Per ricevere broadcast non serve alcuna opzione.
 *
 * Avvio (porta, numero messaggi 0=infiniti):
 *   node broadcast-receiver.js 6100 3
 *
 * Output atteso con "node broadcast-sender.js 192.168.1.20/24 6100 3":
 *   PRONTO porta 6100 (tutte le interfacce)
 *   RICEVUTO da 192.168.1.20:47613: BROADCAST|1|1796849054779
 *   RICEVUTO da 192.168.1.20:47613: BROADCAST|2|1796849055780
 *   RICEVUTO da 192.168.1.20:47613: BROADCAST|3|1796849056781
 *
 * @author Socket Programming Course
 * @version 1.0
 */
'use strict';
const dgram = require('node:dgram');

const a = process.argv.slice(2);
const port = Number(a[0] ?? 6100);
const count = Number(a[1] ?? 0);
if (!Number.isInteger(port) || port < 1 || port > 65535 || !Number.isInteger(count) || count < 0)
    throw new Error('Porta 1..65535, conteggio >= 0');

const socket = dgram.createSocket('udp4');
let received = 0;
let timer;
const close = () => { clearTimeout(timer); socket.close(); };
const armTimeout = () => {
    if (count === 0) return;
    clearTimeout(timer);
    timer = setTimeout(() => { console.log(`TIMEOUT: nessun datagramma da 10 s (ricevuti ${received})`); close(); }, 10000);
};
socket.on('error', err => { console.error(err.message); process.exitCode = 1; close(); });
process.once('SIGINT', close);
socket.on('listening', () => { console.log(`PRONTO porta ${port} (tutte le interfacce)`); armTimeout(); });
socket.on('message', (data, rinfo) => {
    if (data.length > 1024) { console.log('SCARTATO oltre 1024 byte'); return; }
    console.log(`RICEVUTO da ${rinfo.address}:${rinfo.port}: ${data.toString('utf8')}`);
    received++;
    if (count > 0 && received >= count) close(); else armTimeout();
});
socket.bind(port);                               // Wildcard 0.0.0.0
