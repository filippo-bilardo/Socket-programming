/**
 * Nome dell'Esempio: Mittente broadcast
 * Guida di Riferimento: 11-Broadcast-Networking.md
 *
 * Obiettivo: Inviare datagrammi al broadcast limitato (255.255.255.255) o al broadcast
 * diretto di una sottorete, calcolato da un CIDR.
 *
 * Spiegazione:
 * 1. setBroadcast(true) abilita SO_BROADCAST. In Java è già attivo per impostazione
 *    predefinita, ma chiamarlo rende esplicita l'intenzione; senza l'opzione il sistema
 *    rifiuta l'invio con "Permission denied".
 * 2. La destinazione può essere 255.255.255.255, un broadcast diretto (es. 192.168.1.255)
 *    oppure un CIDR (es. 192.168.1.20/24), da cui si calcola il broadcast.
 * 3. Non esiste join: chiunque ascolti su quella porta nella rete locale riceve il datagramma.
 *
 * Compilazione: javac -encoding UTF-8 *.java
 * Avvio (destinazione, porta, numero messaggi 0=infiniti, intervallo ms; tutti facoltativi):
 *   java BroadcastSender
 *   java BroadcastSender 192.168.1.20/24 6100 3 1000
 *   java BroadcastSender 127.255.255.255 6100 3 1000     (prova sul solo PC, Linux)
 *
 * Output atteso:
 *   INVIO broadcast a 192.168.1.255:6100
 *   INVIATO BROADCAST|1|1796849054779
 *   INVIATO BROADCAST|2|1796849055780
 *   INVIATO BROADCAST|3|1796849056781
 *
 * @author Socket Programming Course
 * @version 1.0
 */

import java.net.*;
import java.nio.charset.StandardCharsets;

public class BroadcastSender {
    public static void main(String[] args) throws Exception {
        String target = args.length > 0 ? args[0] : "255.255.255.255";
        int port = args.length > 1 ? Integer.parseInt(args[1]) : 6100;
        int count = args.length > 2 ? Integer.parseInt(args[2]) : 3;
        int interval = args.length > 3 ? Integer.parseInt(args[3]) : 1000;
        if (port < 1 || port > 65535 || count < 0 || interval < 1)
            throw new IllegalArgumentException("Porta 1..65535, conteggio >= 0, intervallo > 0");

        // Un CIDR viene convertito nel suo broadcast diretto (bit host a 1).
        InetAddress destination = target.contains("/") ? directedBroadcast(target) : InetAddress.getByName(target);
        if (!(destination instanceof Inet4Address)) throw new IllegalArgumentException("Il broadcast esiste solo in IPv4");

        try (DatagramSocket socket = new DatagramSocket()) {   // Porta effimera
            socket.setBroadcast(true);                          // SO_BROADCAST
            System.out.println("INVIO broadcast a " + destination.getHostAddress() + ":" + port);
            for (int i = 1; count == 0 || i <= count; i++) {
                String text = "BROADCAST|" + i + "|" + System.currentTimeMillis();
                byte[] data = text.getBytes(StandardCharsets.UTF_8);
                socket.send(new DatagramPacket(data, data.length, destination, port));
                System.out.println("INVIATO " + text);
                if (count == 0 || i < count) Thread.sleep(interval); // Mai raffiche: ogni host della rete deve elaborarle
            }
        }
    }

    // Calcola il broadcast diretto di "indirizzo/prefisso" (prefisso 0..30).
    static InetAddress directedBroadcast(String cidr) throws UnknownHostException {
        String[] p = cidr.split("/");
        byte[] b = InetAddress.getByName(p[0]).getAddress();
        int prefix = Integer.parseInt(p[1]);
        if (b.length != 4 || prefix < 0 || prefix > 30) throw new IllegalArgumentException("Richiesto IPv4/prefisso con prefisso 0..30");
        int ip = ((b[0] & 0xff) << 24) | ((b[1] & 0xff) << 16) | ((b[2] & 0xff) << 8) | (b[3] & 0xff);
        int mask = prefix == 0 ? 0 : -1 << (32 - prefix);
        int bc = ip | ~mask;                                    // Bit di rete invariati, bit host a 1
        return InetAddress.getByAddress(new byte[]{(byte) (bc >>> 24), (byte) (bc >>> 16), (byte) (bc >>> 8), (byte) bc});
    }
}
