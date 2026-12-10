/**
 * Nome dell'Esempio: Esercizio a - mittente multicast (soluzione di riferimento)
 * Guida di Riferimento: 10-Socket-Multicast-Java.md
 *
 * Obiettivo: Inviare un singolo messaggio di testo UTF-8 al gruppo 239.255.0.10:6010 con TTL 1.
 *
 * Spiegazione:
 * 1. Il mittente non fa join: per inviare a un gruppo basta indicarlo come destinazione.
 * 2. La lunghezza del datagramma è in byte UTF-8 ("è" occupa 2 byte), massimo 1024.
 * 3. L'interfaccia di uscita è quella scelta da MulticastSupport (o da MULTICAST_IFACE).
 *
 * Compilazione: javac -encoding UTF-8 *.java
 * Avvio: java Sender "messaggio" [porta] [gruppo]
 *   java Sender "Caffè"
 *   java Sender bye          (termina i ricevitori)
 *
 * Output atteso:
 *   INVIATO 6 byte a 239.255.0.10:6010 tramite eth0
 *
 * @author Socket Programming Course
 * @version 1.0
 */

import java.net.*;
import java.nio.charset.StandardCharsets;

public class Sender {
    public static void main(String[] args) throws Exception {
        String message = args.length > 0 ? args[0] : "Ciao gruppo!";
        int port = args.length > 1 ? Integer.parseInt(args[1]) : 6010;
        InetAddress group = MulticastSupport.group(args.length > 2 ? args[2] : "239.255.0.10");

        byte[] data = message.getBytes(StandardCharsets.UTF_8);   // Byte, non caratteri
        if (data.length > 1024) throw new IllegalArgumentException("Messaggio oltre 1024 byte");

        NetworkInterface ni = MulticastSupport.networkInterface();
        try (MulticastSocket socket = new MulticastSocket()) {
            socket.setNetworkInterface(ni);
            socket.setTimeToLive(1);                                 // Solo la rete locale
            socket.setOption(StandardSocketOptions.IP_MULTICAST_LOOP, true);
            socket.send(new DatagramPacket(data, data.length, group, port));
            System.out.println("INVIATO " + data.length + " byte a " + group.getHostAddress() + ":" + port + " tramite " + ni.getName());
        }
    }
}
