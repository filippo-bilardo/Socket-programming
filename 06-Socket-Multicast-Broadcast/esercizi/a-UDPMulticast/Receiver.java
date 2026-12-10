/**
 * Nome dell'Esempio: Esercizio a - ricevitore multicast (soluzione di riferimento)
 * Guida di Riferimento: 10-Socket-Multicast-Java.md
 *
 * Obiettivo: Aderire al gruppo 239.255.0.10:6010, stampare ogni messaggio con il mittente
 * e terminare con "bye", lasciando il gruppo.
 *
 * Spiegazione:
 * 1. MulticastSupport.receiver(): SO_REUSEADDR, bind, join sull'interfaccia scelta.
 *    Si possono avviare più ricevitori sullo stesso PC.
 * 2. setLength() prima di ogni receive: dopo un messaggio corto il successivo, più lungo,
 *    non deve essere troncato.
 * 3. Buffer di 1025 byte: un datagramma di 1025 byte indica un messaggio oltre il limite.
 * 4. leaveGroup() nel finally.
 *
 * Compilazione: javac -encoding UTF-8 *.java
 * Avvio: java Receiver [porta] [gruppo]
 *
 * Output atteso con i messaggi "a", "Un messaggio più lungo, con caffè" e "bye":
 *   PRONTO 239.255.0.10:6010 interfaccia=eth0
 *   [192.168.1.20] a
 *   [192.168.1.20] Un messaggio più lungo, con caffè
 *   [192.168.1.20] bye
 *   FINE: lasciato il gruppo 239.255.0.10
 *
 * @author Socket Programming Course
 * @version 1.0
 */

import java.net.*;
import java.nio.charset.StandardCharsets;

public class Receiver {
    public static void main(String[] args) throws Exception {
        int port = args.length > 0 ? Integer.parseInt(args[0]) : 6010;
        InetAddress group = MulticastSupport.group(args.length > 1 ? args[1] : "239.255.0.10");
        NetworkInterface ni = MulticastSupport.networkInterface();

        try (MulticastSocket socket = MulticastSupport.receiver(group, port, ni)) {
            System.out.println("PRONTO " + group.getHostAddress() + ":" + port + " interfaccia=" + ni.getName());
            byte[] buffer = new byte[1025];
            DatagramPacket packet = new DatagramPacket(buffer, buffer.length);
            try {
                while (true) {
                    packet.setLength(buffer.length);
                    socket.receive(packet);
                    if (packet.getLength() > 1024) { System.out.println("SCARTATO messaggio oltre 1024 byte"); continue; }
                    String text = new String(buffer, 0, packet.getLength(), StandardCharsets.UTF_8);
                    System.out.println("[" + packet.getAddress().getHostAddress() + "] " + text);
                    if (text.equals("bye")) break;
                }
            } finally {
                socket.leaveGroup(new InetSocketAddress(group, port), ni);
                System.out.println("FINE: lasciato il gruppo " + group.getHostAddress());
            }
        }
    }
}
