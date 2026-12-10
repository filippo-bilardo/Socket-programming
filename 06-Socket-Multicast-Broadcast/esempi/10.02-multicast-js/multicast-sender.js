/**
 * Nome dell'Esempio: Mittente multicast Node.js
 * Guida di Riferimento: 10-Socket-Multicast-Java.md
 *
 * Obiettivo: Stesso protocollo e stessi parametri di MulticastSender.java, per prove
 * incrociate Java ↔ Node.js.
 *
 * Spiegazione:
 * 1. Le opzioni multicast si impostano dopo il bind (evento 'listening').
 * 2. setMulticastInterface(ip) sceglie la scheda di uscita; setMulticastTTL il numero di hop.
 * 3. setMulticastLoopback(true) consegna una copia anche ai ricevitori dello stesso PC.
 *
 * Avvio (gruppo, porta, numero messaggi 0=infiniti, intervallo ms, TTL; tutti facoltativi):
 *   node multicast-sender.js 239.255.0.1 6000 5 1000 1
 *
 * Output atteso:
 *   INVIO a 239.255.0.1:6000 interfaccia=192.168.1.20 TTL=1
 *   INVIATO MULTICAST|1|1796849059486
 *   ...
 *
 * @author Socket Programming Course
 * @version 1.0
 */
'use strict';
const dgram = require('node:dgram');
const ms = require('./multicast-support');

const a = process.argv.slice(2);
const groupIp = ms.group(a[0]);
const port = ms.integer(a[1], 6000, 1, 65535, 'Porta');
const count = ms.integer(a[2], 5, 0, 1e9, 'Conteggio');
const interval = ms.integer(a[3], 1000, 1, 3600000, 'Intervallo');
const ttl = ms.integer(a[4], 1, 0, 255, 'TTL');

ms.chooseInterface().then(iface => {
    const socket = dgram.createSocket('udp4');
    let sent = 0;
    let timer;
    const close = () => { clearTimeout(timer); socket.close(); };
    socket.on('error', err => { console.error(err.message); process.exitCode = 1; close(); });
    process.once('SIGINT', close);

    socket.bind(0, () => {                         // Porta effimera, come in Java
        socket.setMulticastInterface(iface);
        socket.setMulticastTTL(ttl);
        socket.setMulticastLoopback(true);
        console.log(`INVIO a ${groupIp}:${port} interfaccia=${iface} TTL=${ttl}`);
        const sendNext = () => {
            sent++;
            const text = `MULTICAST|${sent}|${Date.now()}`;
            socket.send(Buffer.from(text, 'utf8'), port, groupIp, err => {
                if (err) { console.error(err.message); process.exitCode = 1; close(); return; }
                console.log('INVIATO ' + text);
                if (count > 0 && sent >= count) close();
                else timer = setTimeout(sendNext, interval);   // Il prossimo invio parte dopo il precedente
            });
        };
        sendNext();
    });
}).catch(err => { console.error(err.message); process.exitCode = 1; });
