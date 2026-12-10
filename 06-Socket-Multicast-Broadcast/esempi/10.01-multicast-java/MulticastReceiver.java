/**
 * Nome dell'Esempio: Ricevitore multicast
 * Guida di Riferimento: 10-Socket-Multicast-Java.md
 *
 * Obiettivo: Aderire a un gruppo multicast su un'interfaccia scelta, ricevere i datagrammi
 * e lasciare il gruppo alla fine. Più ricevitori possono girare sullo stesso PC.
 *
 * Spiegazione:
 * 1. MulticastSupport.receiver() imposta SO_REUSEADDR, fa bind sulla porta e joinGroup.
 * 2. joinGroup(SocketAddress, NetworkInterface) è la forma da usare: quelle con il solo
 *    InetAddress sono deprecate dal JDK 14 perché lasciano al sistema la scelta della scheda.
 * 3. Il pacchetto ricevuto contiene l'indirizzo del mittente (unicast), non quello del gruppo.
 * 4. setLength() ripristina la capacità del pacchetto prima di ogni receive.
 * 5. leaveGroup() nel finally; in ogni caso il sistema lascia il gruppo quando il socket si chiude.
 *
 * Compilazione: javac -encoding UTF-8 *.java
 * Avvio (gruppo, porta, numero messaggi 0=infiniti; tutti facoltativi):
 *   java MulticastReceiver
 *   java MulticastReceiver 239.255.0.1 6000 5
 * Per una prova sul solo PC: MULTICAST_IFACE=127.0.0.1 (Linux/macOS) oppure
 * $env:MULTICAST_IFACE="127.0.0.1" (PowerShell) in tutti i terminali.
 *
 * Output atteso con "java MulticastSender 239.255.0.1 6000 3":
 *   PRONTO gruppo 239.255.0.1:6000 interfaccia=eth0 (192.168.1.20)
 *   RICEVUTO da 192.168.1.20:51562 (25 byte): MULTICAST|1|1796849059486
 *   RICEVUTO da 192.168.1.20:51562 (25 byte): MULTICAST|2|1796849060487
 *   RICEVUTO da 192.168.1.20:51562 (25 byte): MULTICAST|3|1796849061488
 *   LASCIATO il gruppo 239.255.0.1
 * Con un conteggio finito il ricevitore si ferma dopo 10 s senza datagrammi (TIMEOUT).
 *
 * @author Socket Programming Course
 * @version 1.0
 */

import java.net.*;
import java.nio.charset.StandardCharsets;

public class MulticastReceiver {
    private static final int MAX_BYTES = 1024; // Limite applicativo del messaggio

    public static void main(String[] args) throws Exception {
        InetAddress group = MulticastSupport.group(args.length > 0 ? args[0] : "239.255.0.1");
        int port = args.length > 1 ? Integer.parseInt(args[1]) : 6000;
        int count = args.length > 2 ? Integer.parseInt(args[2]) : 0;
        if (port < 1 || port > 65535 || count < 0) throw new IllegalArgumentException("Porta 1..65535, conteggio >= 0");

        NetworkInterface ni = MulticastSupport.networkInterface();
        InetSocketAddress groupAddress = new InetSocketAddress(group, port);

        try (MulticastSocket socket = MulticastSupport.receiver(group, port, ni)) {
            // Con un numero finito di messaggi la prova deve terminare anche se UDP ne perde qualcuno.
            if (count > 0) socket.setSoTimeout(10_000);
            System.out.println("PRONTO gruppo " + group.getHostAddress() + ":" + port
                    + " interfaccia=" + ni.getName() + " (" + MulticastSupport.ipv4(ni) + ")");

            // Un byte in più rispetto al limite: se arrivano 1025 byte il messaggio era troppo lungo.
            byte[] buffer = new byte[MAX_BYTES + 1];
            DatagramPacket packet = new DatagramPacket(buffer, buffer.length);
            try {
                int received = 0;
                while (count == 0 || received < count) {
                    packet.setLength(buffer.length);     // Il receive precedente può aver ridotto la lunghezza
                    try {
                        socket.receive(packet);          // Bloccante fino al prossimo datagramma del gruppo
                    } catch (SocketTimeoutException e) {
                        System.out.println("TIMEOUT: nessun datagramma da 10 s (ricevuti " + received + ")");
                        break;
                    }
                    if (packet.getLength() > MAX_BYTES) {
                        System.out.println("SCARTATO messaggio oltre " + MAX_BYTES + " byte");
                        continue;
                    }
                    // Decodifica solo i byte ricevuti, non l'intero buffer.
                    String text = new String(packet.getData(), packet.getOffset(), packet.getLength(), StandardCharsets.UTF_8);
                    System.out.println("RICEVUTO da " + packet.getAddress().getHostAddress() + ":" + packet.getPort()
                            + " (" + packet.getLength() + " byte): " + text);
                    received++;
                }
            } finally {
                // Stessa coppia gruppo/interfaccia usata nel join.
                socket.leaveGroup(groupAddress, ni);
                System.out.println("LASCIATO il gruppo " + group.getHostAddress());
            }
        }
    }
}
