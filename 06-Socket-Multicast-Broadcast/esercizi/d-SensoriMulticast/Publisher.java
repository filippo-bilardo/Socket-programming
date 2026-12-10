/**
 * Nome dell'Esempio: Esercizio d - pubblicatore di letture di un sensore (fornito)
 * Guida di Riferimento: 10-Socket-Multicast-Java.md
 *
 * Obiettivo: Simulare un sensore di temperatura che pubblica una lettura al secondo sul
 * gruppo 239.255.0.4:6030. Serve come sorgente di dati per il Subscriber da realizzare.
 * Può simulare perdite e duplicati per verificare il Subscriber.
 *
 * Spiegazione:
 * 1. Formato: SENSORE|id|avvio|seq|timestamp-ms|valore   (UTF-8, valore con il punto decimale)
 *    es. SENSORE|aula12|5f3a9c01|17|1796849059486|21.4
 * 2. "avvio" è un numero casuale scelto all'avvio: se il Publisher riparte, seq ricomincia
 *    da 1 ma "avvio" cambia, così il Subscriber distingue un riavvio da un duplicato.
 * 3. Perdita simulata: con la probabilità indicata la lettura NON viene inviata, ma seq
 *    avanza comunque, esattamente come se il datagramma fosse andato perso in rete.
 * 4. Duplicato simulato: con la probabilità indicata lo stesso datagramma viene inviato due volte.
 *
 * Compilazione: javac -encoding UTF-8 *.java
 * Avvio: java Publisher <id> [intervallo-ms] [perdita-%] [duplicati-%] [conteggio 0=infinito]
 *   java Publisher aula12
 *   java Publisher lab3 500 10 5 40
 *
 * Output atteso (con perdita e duplicati i numeri cambiano a ogni esecuzione):
 *   PUBBLICO sensore lab3 avvio=5f3a9c01 su 239.255.0.4:6030 interfaccia=eth0
 *   INVIATO SENSORE|lab3|5f3a9c01|1|1796849059486|20.3
 *   INVIATO SENSORE|lab3|5f3a9c01|2|1796849059987|20.6
 *   SALTATO seq 3 (perdita simulata)
 *   INVIATO SENSORE|lab3|5f3a9c01|4|1796849060988|21.0
 *   INVIATO 2 volte SENSORE|lab3|5f3a9c01|5|1796849061489|21.2 (duplicato simulato)
 *
 * @author Socket Programming Course
 * @version 1.0
 */

import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.concurrent.ThreadLocalRandom;

public class Publisher {
    static final String GROUP = "239.255.0.4";
    static final int PORT = 6030;

    public static void main(String[] args) throws Exception {
        if (args.length == 0) {
            System.out.println("java Publisher <id> [intervallo-ms] [perdita-%] [duplicati-%] [conteggio]");
            return;
        }
        String id = args[0];
        int interval = args.length > 1 ? Integer.parseInt(args[1]) : 1000;
        int lossPct = args.length > 2 ? Integer.parseInt(args[2]) : 0;
        int dupPct = args.length > 3 ? Integer.parseInt(args[3]) : 0;
        int count = args.length > 4 ? Integer.parseInt(args[4]) : 0;
        int port = args.length > 5 ? Integer.parseInt(args[5]) : PORT;
        // L'id finisce in un campo separato da "|": deve essere breve e senza separatori.
        if (!id.matches("[A-Za-z0-9_-]{1,32}") || interval < 100 || lossPct < 0 || lossPct > 100
                || dupPct < 0 || dupPct > 100 || count < 0)
            throw new IllegalArgumentException("id [A-Za-z0-9_-], intervallo >= 100 ms, percentuali 0..100, conteggio >= 0");

        InetAddress group = MulticastSupport.group(GROUP);
        NetworkInterface ni = MulticastSupport.networkInterface();
        ThreadLocalRandom rnd = ThreadLocalRandom.current();
        String run = String.format("%08x", rnd.nextInt());       // Identifica questo avvio

        try (MulticastSocket socket = new MulticastSocket()) {
            socket.setNetworkInterface(ni);
            socket.setTimeToLive(1);
            socket.setOption(StandardSocketOptions.IP_MULTICAST_LOOP, true);
            System.out.println("PUBBLICO sensore " + id + " avvio=" + run + " su " + GROUP + ":" + port + " interfaccia=" + ni.getName());

            double base = 18 + rnd.nextDouble() * 4;                // Temperatura iniziale fra 18 e 22 °C
            for (long seq = 1; count == 0 || seq <= count; seq++) {
                // Andamento lento più un piccolo rumore: valori plausibili per un'aula.
                double value = base + 2 * Math.sin(seq / 20.0) + rnd.nextGaussian() * 0.2;
                // Locale.ROOT: il separatore decimale è sempre il punto, indipendentemente dal PC.
                String text = String.format(Locale.ROOT, "SENSORE|%s|%s|%d|%d|%.1f", id, run, seq, System.currentTimeMillis(), value);

                if (rnd.nextInt(100) < lossPct) {
                    System.out.println("SALTATO seq " + seq + " (perdita simulata)");
                } else {
                    byte[] data = text.getBytes(StandardCharsets.UTF_8);
                    DatagramPacket packet = new DatagramPacket(data, data.length, group, port);
                    socket.send(packet);
                    if (rnd.nextInt(100) < dupPct) {
                        socket.send(packet);                        // Stesso contenuto, stessa seq
                        System.out.println("INVIATO 2 volte " + text + " (duplicato simulato)");
                    } else {
                        System.out.println("INVIATO " + text);
                    }
                }
                if (count == 0 || seq < count) Thread.sleep(interval);
            }
        }
    }
}
