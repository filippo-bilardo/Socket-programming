/**
 * Nome dell'Esempio: Mittente multicast
 * Guida di Riferimento: 10-Socket-Multicast-Java.md
 *
 * Obiettivo: Inviare una serie di datagrammi a un gruppo multicast IPv4, scegliendo
 * interfaccia di uscita e TTL. Il mittente non deve aderire al gruppo.
 *
 * Spiegazione:
 * 1. Un MulticastSocket con porta effimera basta per inviare.
 * 2. setNetworkInterface() fissa la scheda di uscita: con Wi-Fi, VPN o adattatori
 *    virtuali la scelta del sistema potrebbe non essere quella voluta.
 * 3. setTimeToLive() limita il numero di router attraversati (1 = solo la rete locale).
 * 4. IP_MULTICAST_LOOP consegna una copia anche ai ricevitori dello stesso PC.
 * 5. Il datagramma è indirizzato a gruppo:porta, come un normale invio UDP.
 *
 * Compilazione: javac -encoding UTF-8 *.java
 * Avvio (gruppo, porta, numero messaggi 0=infiniti, intervallo ms, TTL; tutti facoltativi):
 *   java MulticastSender
 *   java MulticastSender 239.255.0.1 6000 5 1000 1
 *
 * Output atteso (avvia prima almeno un MulticastReceiver):
 *   INVIO a 239.255.0.1:6000 interfaccia=eth0 (192.168.1.20) TTL=1
 *   INVIATO MULTICAST|1|1796849059486
 *   INVIATO MULTICAST|2|1796849060487
 *   ...
 *   INVIATO MULTICAST|5|1796849063490
 * "INVIATO" conferma solo l'invio locale: UDP non comunica se e chi ha ricevuto.
 *
 * @author Socket Programming Course
 * @version 1.0
 */

import java.net.*;
import java.nio.charset.StandardCharsets;

public class MulticastSender {
    public static void main(String[] args) throws Exception {
        InetAddress group = MulticastSupport.group(args.length > 0 ? args[0] : "239.255.0.1");
        int port = args.length > 1 ? Integer.parseInt(args[1]) : 6000;
        int count = args.length > 2 ? Integer.parseInt(args[2]) : 5;
        int interval = args.length > 3 ? Integer.parseInt(args[3]) : 1000;
        int ttl = args.length > 4 ? Integer.parseInt(args[4]) : 1;
        // Controlla i parametri prima di aprire il socket.
        if (port < 1 || port > 65535 || count < 0 || interval < 1 || ttl < 0 || ttl > 255)
            throw new IllegalArgumentException("Porta 1..65535, conteggio >= 0, intervallo > 0, TTL 0..255");

        NetworkInterface ni = MulticastSupport.networkInterface();
        try (MulticastSocket socket = new MulticastSocket()) {      // Porta locale effimera
            socket.setNetworkInterface(ni);                         // Scheda di uscita
            socket.setTimeToLive(ttl);                              // Equivale a IP_MULTICAST_TTL
            socket.setOption(StandardSocketOptions.IP_MULTICAST_LOOP, true);
            System.out.println("INVIO a " + group.getHostAddress() + ":" + port + " interfaccia=" + ni.getName()
                    + " (" + MulticastSupport.ipv4(ni) + ") TTL=" + ttl);

            for (int i = 1; count == 0 || i <= count; i++) {
                String text = "MULTICAST|" + i + "|" + System.currentTimeMillis();
                byte[] data = text.getBytes(StandardCharsets.UTF_8);
                // Destinazione = gruppo e porta: tutti i membri in ascolto su quella porta ricevono una copia.
                socket.send(new DatagramPacket(data, data.length, group, port));
                System.out.println("INVIATO " + text);
                if (count == 0 || i < count) Thread.sleep(interval); // Ritmo costante: niente raffiche sulla rete
            }
        }
    }
}
