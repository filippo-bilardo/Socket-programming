// Una riga UTF-8 inviata e una risposta letta fino a newline. Porta 8765.
//
// Avvio (con TcpServer.java o TcpServer.js già in ascolto): node TcpClient.js
// Output atteso del client:
//   Risposta ricevuta: Risposta dal server: CIAO DAL CLIENT NODE.JS!
const net = require('net');

// La callback di createConnection viene chiamata a handshake completato.
const client = net.createConnection({host: 'localhost', port: 8765}, () => {
    client.write('Ciao dal client Node.js!\n'); // Il newline delimita il messaggio.
});
client.setEncoding('utf8');
// Se la risposta non arriva entro 5 s la connessione viene distrutta con errore.
client.setTimeout(5000, () => client.destroy(new Error('Timeout risposta')));
let pending = '';       // Accumula i frammenti finché non arriva il newline.
let complete = false;
client.on('data', chunk => {
    pending += chunk;
    const end = pending.indexOf('\n');
    if (end !== -1 && !complete) {
        complete = true;
        console.log('Risposta ricevuta: ' + pending.slice(0, end).replace(/\r$/, ''));
        client.end(); // Chiusura ordinata del lato client.
    }
});
// 'end' segnala il FIN del server: se la riga non è completa la risposta è troncata.
client.on('end', () => { if (!complete) console.error('Risposta incompleta'); });
client.on('error', err => console.error('Errore:', err.message));
