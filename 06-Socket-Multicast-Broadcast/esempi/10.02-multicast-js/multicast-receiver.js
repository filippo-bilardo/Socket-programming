/**
 * Nome dell'Esempio: Ricevitore multicast Node.js
 * Guida di Riferimento: 10-Socket-Multicast-Java.md
 *
 * Obiettivo: Stesso comportamento di MulticastReceiver.java: join sull'interfaccia
 * scelta, stampa di mittente e contenuto, leave alla fine.
 *
 * Spiegazione:
 * 1. reuseAddr: true permette più ricevitori sulla stessa porta dello stesso PC.
 * 2. addMembership(gruppo, ipInterfaccia) si chiama dopo il bind; dropMembership lascia il gruppo.
 * 3. Ogni evento 'message' corrisponde a un datagramma; rinfo contiene indirizzo e porta del mittente.
 *
 * Avvio (gruppo, porta, numero messaggi 0=infiniti; tutti facoltativi):
 *   node multicast-receiver.js 239.255.0.1 6000 5
 *
 * Output atteso con "java MulticastSender 239.255.0.1 6000 3":
 *   PRONTO gruppo 239.255.0.1:6000 interfaccia=192.168.1.20
 *   RICEVUTO da 192.168.1.20:51562 (25 byte): MULTICAST|1|1796849059486
 *   RICEVUTO da 192.168.1.20:51562 (25 byte): MULTICAST|2|1796849060487
 *   RICEVUTO da 192.168.1.20:51562 (25 byte): MULTICAST|3|1796849061488
 *   LASCIATO il gruppo 239.255.0.1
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
const count = ms.integer(a[2], 0, 0, 1e9, 'Conteggio');

ms.chooseInterface().then(iface => {
    const socket = dgram.createSocket({type: 'udp4', reuseAddr: true});
    let received = 0;
    let timer;
    let closed = false;
    const close = () => {
        if (closed) return;
        closed = true;
        clearTimeout(timer);
        try { socket.dropMembership(groupIp, iface); console.log('LASCIATO il gruppo ' + groupIp); } catch (ignored) { }
        socket.close();
    };
    // Con un conteggio finito la prova termina dopo 10 s senza datagrammi.
    const armTimeout = () => {
        if (count === 0) return;
        clearTimeout(timer);
        timer = setTimeout(() => { console.log(`TIMEOUT: nessun datagramma da 10 s (ricevuti ${received})`); close(); }, 10000);
    };
    socket.on('error', err => { console.error(err.message); process.exitCode = 1; close(); });
    process.once('SIGINT', close);

    socket.on('listening', () => {
        socket.addMembership(groupIp, iface);        // Join: il sistema invia un IGMP Membership Report
        socket.setMulticastInterface(iface);
        console.log(`PRONTO gruppo ${groupIp}:${port} interfaccia=${iface}`);
        armTimeout();
    });
    socket.on('message', (data, rinfo) => {
        if (data.length > 1024) { console.log('SCARTATO messaggio oltre 1024 byte'); return; }
        console.log(`RICEVUTO da ${rinfo.address}:${rinfo.port} (${data.length} byte): ${data.toString('utf8')}`);
        received++;
        if (count > 0 && received >= count) close(); else armTimeout();
    });
    socket.bind(port);                               // Wildcard 0.0.0.0, come il ricevitore Java
}).catch(err => { console.error(err.message); process.exitCode = 1; });
