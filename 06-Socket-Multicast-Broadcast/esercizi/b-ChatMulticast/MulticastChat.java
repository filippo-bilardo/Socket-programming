/**
 * Nome dell'Esempio: Esercizio b - chat multicast (SCHELETRO DA COMPLETARE)
 * Guida di Riferimento: 10-Socket-Multicast-Java.md
 *
 * Obiettivo: Realizzare una chat senza server: ogni istanza invia i messaggi al gruppo
 * 239.255.0.3:6020 e riceve quelli degli altri con un thread dedicato.
 *
 * Spiegazione (cosa devi implementare, vedi README.md):
 * 1. run(): apertura del socket con MulticastSupport, avvio del thread ricevitore,
 *    invio di JOIN, ciclo di lettura della console, invio di LEAVE, chiusura.
 * 2. send(): costruzione del messaggio TIPO|id|seq|nome|testo e invio al gruppo.
 * 3. receiveLoop(): ricezione, validazione, filtro dei propri messaggi, controllo della
 *    sequenza e stampa.
 * 4. close(): arresto ordinato (leave, chiusura del socket, attesa del thread).
 * I metodi enc()/dec() e la struttura dei campi sono già pronti.
 *
 * Compilazione: javac -encoding UTF-8 *.java
 * Avvio (dopo aver completato i TODO): java MulticastChat Anna
 * Prima del completamento il programma termina con "TODO: ..." (UnsupportedOperationException).
 *
 * Output atteso a esercizio completato (istanza di Bruno, mentre Anna scrive e poi esce):
 *   Chat su 239.255.0.3:6020 come 'Bruno' (interfaccia eth0). /quit per uscire.
 *   * Anna entra nella chat (192.168.1.20)
 *   [Anna] ciao a tutti
 *   [Anna] una riga con caffè e | barra
 *   * Anna lascia la chat
 *
 * @author Socket Programming Course
 * @version 1.0
 */

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class MulticastChat {
    static final String GROUP = "239.255.0.3";
    static final int PORT = 6020;
    static final int MAX_BYTES = 1024;

    // Identità dell'istanza: distingue due utenti con lo stesso nome e permette di filtrare i propri messaggi.
    private final String id = UUID.randomUUID().toString();
    private final String name;
    private long seq = 0;                                   // Numero di sequenza dei messaggi inviati

    private InetAddress group;
    private NetworkInterface ni;
    private MulticastSocket socket;
    private Thread receiver;
    // volatile: scritto dal thread principale in close(), letto dal thread ricevitore.
    private volatile boolean closing = false;
    // Ultima sequenza vista per ogni istanza remota: serve a rilevare perdite e duplicati.
    private final Map<String, Long> lastSeq = new ConcurrentHashMap<>();

    MulticastChat(String name) { this.name = name; }

    public static void main(String[] args) throws Exception {
        String name = args.length > 0 ? args[0] : System.getProperty("user.name", "anonimo");
        int port = args.length > 1 ? Integer.parseInt(args[1]) : PORT;
        new MulticastChat(name).run(port);
    }

    void run(int port) throws IOException {
        // TODO 1: group = MulticastSupport.group(GROUP); ni = MulticastSupport.networkInterface();
        //         socket = MulticastSupport.receiver(group, port, ni); socket.setTimeToLive(1);
        // TODO 2: crea e avvia il thread ricevitore che esegue receiveLoop().
        // TODO 3: invia JOIN; leggi la console in UTF-8 con BufferedReader:
        //         "/quit" o EOF (readLine() == null) terminano SOLO questa istanza;
        //         ogni altra riga non vuota diventa un messaggio MSG.
        // TODO 4: invia LEAVE e, in un blocco finally, chiama close().
        throw new UnsupportedOperationException("TODO: implementa run() seguendo README.md");
    }

    /** Invia TIPO|id|seq|nome|testo; restituisce false se il messaggio supera MAX_BYTES. */
    boolean send(String type, String text, int port) throws IOException {
        // TODO 5: incrementa seq, costruisci il payload con enc(name) ed enc(text),
        //         controlla la lunghezza in byte UTF-8 e invia il DatagramPacket al gruppo.
        throw new UnsupportedOperationException("TODO: implementa send()");
    }

    void receiveLoop() {
        // TODO 6: buffer di MAX_BYTES + 1 byte; ciclo finché !closing:
        //         setLength, receive, scarta i messaggi troppo lunghi o malformati (5 campi, seq numerica, UUID valido),
        //         ignora quelli con il proprio id, confronta seq con lastSeq (perdite, duplicati),
        //         stampa JOIN / MSG / LEAVE.
        // TODO 7: una SocketException durante la chiusura è normale: segnala l'errore solo se !closing.
        throw new UnsupportedOperationException("TODO: implementa receiveLoop()");
    }

    void close() {
        // TODO 8: closing = true; leaveGroup con la stessa coppia gruppo/interfaccia del join;
        //         socket.close() (sblocca receive); receiver.join(1000).
        throw new UnsupportedOperationException("TODO: implementa close()");
    }

    // I campi di testo sono codificati: un "|" nel testo non rompe il formato del messaggio.
    static String enc(String s) { return URLEncoder.encode(s, StandardCharsets.UTF_8); }
    static String dec(String s) { return URLDecoder.decode(s, StandardCharsets.UTF_8); }
}
