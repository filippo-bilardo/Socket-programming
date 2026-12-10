/**
 * Nome dell'Esempio: Ricevitore broadcast
 * Guida di Riferimento: 11-Broadcast-Networking.md
 *
 * Obiettivo: Ricevere i datagrammi broadcast diretti a una porta e mostrare chi li ha inviati.
 *
 * Spiegazione:
 * 1. Il ricevitore è un normale DatagramSocket: per il broadcast non esiste join.
 * 2. Il bind va fatto sull'indirizzo jolly 0.0.0.0 (il costruttore con la sola porta):
 *    su Linux un socket associato a un IP unicast specifico non riceve i broadcast.
 * 3. Un solo ricevitore per porta e per PC: senza SO_REUSEADDR il secondo bind fallisce
 *    con BindException. Per più ricevitori sullo stesso PC si usa il multicast.
 * 4. Il pacchetto riporta l'indirizzo unicast del mittente, utile per rispondergli.
 *
 * Compilazione: javac -encoding UTF-8 *.java
 * Avvio (porta, numero messaggi 0=infiniti; facoltativi):
 *   java BroadcastReceiver
 *   java BroadcastReceiver 6100 3
 *
 * Output atteso con "java BroadcastSender 192.168.1.20/24 6100 3" eseguito su 192.168.1.20:
 *   PRONTO porta 6100 (tutte le interfacce)
 *   RICEVUTO da 192.168.1.20:47613: BROADCAST|1|1796849054779
 *   RICEVUTO da 192.168.1.20:47613: BROADCAST|2|1796849055780
 *   RICEVUTO da 192.168.1.20:47613: BROADCAST|3|1796849056781
 * Se non arriva nulla per 10 s con un conteggio finito compare "TIMEOUT".
 *
 * @author Socket Programming Course
 * @version 1.0
 */

import java.net.*;
import java.nio.charset.StandardCharsets;

public class BroadcastReceiver {
    public static void main(String[] args) throws Exception {
        int port = args.length > 0 ? Integer.parseInt(args[0]) : 6100;
        int count = args.length > 1 ? Integer.parseInt(args[1]) : 0;
        if (port < 1 || port > 65535 || count < 0) throw new IllegalArgumentException("Porta 1..65535, conteggio >= 0");

        try (DatagramSocket socket = new DatagramSocket(port)) {  // Bind su 0.0.0.0:porta
            if (count > 0) socket.setSoTimeout(10_000);
            System.out.println("PRONTO porta " + port + " (tutte le interfacce)");
            byte[] buffer = new byte[1025];
            DatagramPacket packet = new DatagramPacket(buffer, buffer.length);
            int received = 0;
            while (count == 0 || received < count) {
                packet.setLength(buffer.length);
                try {
                    socket.receive(packet);
                } catch (SocketTimeoutException e) {
                    System.out.println("TIMEOUT: nessun datagramma da 10 s (ricevuti " + received + ")");
                    break;
                }
                if (packet.getLength() > 1024) { System.out.println("SCARTATO oltre 1024 byte"); continue; }
                String text = new String(packet.getData(), packet.getOffset(), packet.getLength(), StandardCharsets.UTF_8);
                System.out.println("RICEVUTO da " + packet.getAddress().getHostAddress() + ":" + packet.getPort() + ": " + text);
                received++;
            }
        }
    }
}
