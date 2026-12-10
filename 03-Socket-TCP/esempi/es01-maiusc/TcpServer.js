// Server TCP Node.js: una riga UTF-8 per connessione, porta 8765.
// Equivalente di TcpServer.java, ma resta in ascolto dopo ogni client.
//
// Avvio: node TcpServer.js
// Output atteso del server:
//   Server in ascolto sulla porta 8765
// Il client (java TcpClient oppure node TcpClient.js) riceve per esempio:
//   Risposta dal server: CIAO DAL CLIENT NODE.JS!
const net = require('net');

// La callback viene eseguita per ogni nuova connessione accettata.
const server = net.createServer(socket => {
    socket.setEncoding('utf8');                         // Gli eventi 'data' forniscono stringhe UTF-8.
    socket.setTimeout(30000, () => socket.destroy());   // Chiude i client inattivi per 30 s.
    let pending = '';      // Accumulatore: un evento 'data' non coincide con un messaggio.
    let answered = false;  // Una sola risposta per connessione.
    socket.on('data', chunk => {
        if (answered) return;
        pending += chunk;
        const end = pending.indexOf('\n');
        if (end !== -1) {
            // Riga completa: rimuove un eventuale \r (client Windows o telnet).
            answered = true;
            const message = pending.slice(0, end).replace(/\r$/, '');
            // end() invia la risposta e poi chiude il lato di scrittura (FIN).
            socket.end('Risposta dal server: ' + message.toUpperCase() + '\n');
        } else if (pending.length > 65536) socket.destroy(); // Riga troppo lunga: protezione memoria.
    });
    socket.on('error', err => console.error('Errore client:', err.message));
});
// Errori del listener, per esempio EADDRINUSE se la porta è occupata.
server.on('error', err => console.error('Errore server:', err.message));
server.listen(8765, () => console.log('Server in ascolto sulla porta 8765'));
