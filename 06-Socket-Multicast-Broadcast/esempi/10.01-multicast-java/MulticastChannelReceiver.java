/**
 * Nome dell'Esempio: Ricevitore multicast con DatagramChannel (NIO) e filtro sulla sorgente
 * Guida di Riferimento: 10-Socket-Multicast-Java.md
 *
 * Obiettivo: Mostrare l'API NIO del multicast: DatagramChannel.join() restituisce una
 * MembershipKey e permette il join "source-specific" (IGMPv3), cioè ricevere da un gruppo
 * solo i datagrammi inviati da una sorgente precisa.
 *
 * Spiegazione:
 * 1. Il canale va aperto con StandardProtocolFamily.INET per usare gruppi IPv4.
 * 2. SO_REUSEADDR prima del bind, come per MulticastSocket.
 * 3. join(gruppo, interfaccia) aderisce a tutte le sorgenti (Any-Source Multicast);
 *    join(gruppo, interfaccia, sorgente) solo a quella sorgente (Source-Specific Multicast).
 * 4. La MembershipKey rappresenta l'adesione: key.drop() equivale a leaveGroup.
 * 5. receive(ByteBuffer) restituisce l'indirizzo del mittente.
 *
 * Compilazione: javac -encoding UTF-8 *.java
 * Avvio (gruppo, porta, numero messaggi, sorgente facoltativa):
 *   java MulticastChannelReceiver 239.255.0.1 6000 3
 *   java MulticastChannelReceiver 239.255.0.1 6000 3 192.168.1.20
 * È compatibile con MulticastSender e con multicast-sender.js.
 *
 * Output atteso con sorgente 192.168.1.20 e "java MulticastSender 239.255.0.1 6000 3" su quel PC:
 *   PRONTO gruppo 239.255.0.1:6000 interfaccia=eth0 sorgente=192.168.1.20 (source-specific)
 *   RICEVUTO da 192.168.1.20:40211 (25 byte): MULTICAST|1|1796849059486
 *   RICEVUTO da 192.168.1.20:40211 (25 byte): MULTICAST|2|1796849060487
 *   RICEVUTO da 192.168.1.20:40211 (25 byte): MULTICAST|3|1796849061488
 *   LASCIATO il gruppo (MembershipKey.drop)
 * Con una sorgente diversa da quella del mittente non arriva nulla: dopo 10 s compare TIMEOUT.
 *
 * @author Socket Programming Course
 * @version 1.0
 */

import java.net.*;
import java.nio.ByteBuffer;
import java.nio.channels.DatagramChannel;
import java.nio.channels.MembershipKey;
import java.nio.channels.SelectionKey;
import java.nio.channels.Selector;
import java.nio.charset.StandardCharsets;

public class MulticastChannelReceiver {
    public static void main(String[] args) throws Exception {
        InetAddress group = MulticastSupport.group(args.length > 0 ? args[0] : "239.255.0.1");
        int port = args.length > 1 ? Integer.parseInt(args[1]) : 6000;
        int count = args.length > 2 ? Integer.parseInt(args[2]) : 0;
        InetAddress source = args.length > 3 ? InetAddress.getByName(args[3]) : null;
        NetworkInterface ni = MulticastSupport.networkInterface();

        // Famiglia IPv4 esplicita: un canale IPv6 non può aderire a un gruppo IPv4 su tutti i sistemi.
        try (DatagramChannel channel = DatagramChannel.open(StandardProtocolFamily.INET);
             Selector selector = Selector.open()) {
            channel.setOption(StandardSocketOptions.SO_REUSEADDR, true);
            channel.bind(new InetSocketAddress(port));
            channel.setOption(StandardSocketOptions.IP_MULTICAST_IF, ni);

            // Con la sorgente il sistema invia un report IGMPv3 di tipo INCLUDE(sorgente).
            MembershipKey key = source == null ? channel.join(group, ni) : channel.join(group, ni, source);
            System.out.println("PRONTO gruppo " + group.getHostAddress() + ":" + port + " interfaccia=" + ni.getName()
                    + (source == null ? " (tutte le sorgenti)" : " sorgente=" + source.getHostAddress() + " (source-specific)"));

            // Il Selector permette un'attesa con timeout anche sul canale NIO.
            channel.configureBlocking(false);
            channel.register(selector, SelectionKey.OP_READ);
            ByteBuffer buffer = ByteBuffer.allocate(1025);
            try {
                int received = 0;
                while (count == 0 || received < count) {
                    if (selector.select(10_000) == 0) {        // Nessun datagramma entro 10 s
                        System.out.println("TIMEOUT: nessun datagramma da 10 s (ricevuti " + received + ")");
                        break;
                    }
                    selector.selectedKeys().clear();
                    buffer.clear();
                    InetSocketAddress sender = (InetSocketAddress) channel.receive(buffer);
                    if (sender == null) continue;              // Risveglio senza dati: riprova
                    buffer.flip();
                    if (buffer.remaining() > 1024) { System.out.println("SCARTATO oltre 1024 byte"); continue; }
                    String text = StandardCharsets.UTF_8.decode(buffer).toString();
                    System.out.println("RICEVUTO da " + sender.getAddress().getHostAddress() + ":" + sender.getPort()
                            + " (" + text.getBytes(StandardCharsets.UTF_8).length + " byte): " + text);
                    received++;
                }
            } finally {
                key.drop();                                    // Equivale a leaveGroup
                System.out.println("LASCIATO il gruppo (MembershipKey.drop)");
            }
        }
    }
}
