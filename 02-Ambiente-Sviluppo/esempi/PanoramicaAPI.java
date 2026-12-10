/**
 * Nome dell'Esempio: Panoramica API java.net
 * Guida di Riferimento: 02-Classi-Networking-Java.md
 *
 * Obiettivo: Usare in un unico programma le classi principali di java.net
 * senza bisogno di un server esterno: InetAddress, InetSocketAddress,
 * ServerSocket/Socket (su loopback), DatagramSocket/DatagramPacket e URI/URL.
 *
 * Spiegazione:
 * 1. Risolve "localhost" e mostra gli indirizzi IPv4/IPv6 ottenuti.
 * 2. Avvia un ServerSocket su una porta libera scelta dal sistema (porta 0),
 *    vi collega un Socket e mostra i due endpoint della connessione.
 * 3. Invia un datagramma UDP a se stesso tramite loopback.
 * 4. Scompone un URI nelle sue parti e lo converte in URL.
 *
 * Esecuzione: javac -encoding UTF-8 PanoramicaAPI.java && java PanoramicaAPI
 *
 * Output atteso (porte effimere e ordine degli indirizzi variano):
 *   == InetAddress ==
 *   localhost -> 127.0.0.1 (Inet4Address, loopback=true)
 *   (su alcuni sistemi anche: localhost -> 0:0:0:0:0:0:0:1 (Inet6Address, loopback=true))
 *   == ServerSocket e Socket (TCP) ==
 *   Server in ascolto su localhost/127.0.0.1:41231
 *   Client: locale /127.0.0.1:52114 -> remoto localhost/127.0.0.1:41231
 *   Server: accettata connessione da /127.0.0.1:52114
 *   == DatagramSocket e DatagramPacket (UDP) ==
 *   Ricevuti 5 byte da /127.0.0.1:44012: "ciao!"
 *   == URI e URL ==
 *   schema=https host=www.example.com porta=8443 percorso=/api/dati query=x=1
 *   URL: https://www.example.com:8443/api/dati?x=1
 *
 * @author Socket Programming Course
 * @version 1.0
 */

import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URI;
import java.net.URL;
import java.nio.charset.StandardCharsets;

public class PanoramicaAPI {
    public static void main(String[] args) throws Exception {
        // 1. InetAddress: risoluzione dei nomi (usa il resolver del sistema).
        System.out.println("== InetAddress ==");
        for (InetAddress address : InetAddress.getAllByName("localhost")) {
            String tipo = address instanceof Inet4Address ? "Inet4Address" : "Inet6Address";
            System.out.println("localhost -> " + address.getHostAddress()
                    + " (" + tipo + ", loopback=" + address.isLoopbackAddress() + ")");
        }

        // 2. TCP su loopback. Porta 0 = il sistema sceglie una porta libera.
        System.out.println("== ServerSocket e Socket (TCP) ==");
        InetAddress loopback = InetAddress.getLoopbackAddress();
        try (ServerSocket server = new ServerSocket(0, 1, loopback)) {
            System.out.println("Server in ascolto su " + server.getLocalSocketAddress());
            // InetSocketAddress = indirizzo IP + porta (un endpoint).
            InetSocketAddress destinazione = new InetSocketAddress(loopback, server.getLocalPort());
            try (Socket client = new Socket()) {
                client.connect(destinazione, 2000); // L'handshake è completato dal sistema operativo...
                try (Socket accettato = server.accept()) { // ...accept() preleva la connessione dalla coda.
                    System.out.println("Client: locale " + client.getLocalSocketAddress()
                            + " -> remoto " + client.getRemoteSocketAddress());
                    System.out.println("Server: accettata connessione da " + accettato.getRemoteSocketAddress());
                }
            }
        }

        // 3. UDP: nessuna connessione, ogni DatagramPacket porta con sé la destinazione.
        System.out.println("== DatagramSocket e DatagramPacket (UDP) ==");
        try (DatagramSocket socket = new DatagramSocket(0, loopback)) {
            socket.setSoTimeout(2000); // Su UDP un datagramma può andare perso: mai attendere all'infinito.
            byte[] dati = "ciao!".getBytes(StandardCharsets.UTF_8);
            socket.send(new DatagramPacket(dati, dati.length, socket.getLocalSocketAddress()));
            DatagramPacket ricevuto = new DatagramPacket(new byte[1024], 1024);
            socket.receive(ricevuto);
            String testo = new String(ricevuto.getData(), 0, ricevuto.getLength(), StandardCharsets.UTF_8);
            System.out.println("Ricevuti " + ricevuto.getLength() + " byte da "
                    + ricevuto.getSocketAddress() + ": \"" + testo + "\"");
        }

        // 4. URI: analisi sintattica, nessun accesso alla rete. toURL() serve per aprire connessioni.
        System.out.println("== URI e URL ==");
        URI uri = URI.create("https://www.example.com:8443/api/dati?x=1");
        System.out.println("schema=" + uri.getScheme() + " host=" + uri.getHost() + " porta=" + uri.getPort()
                + " percorso=" + uri.getPath() + " query=" + uri.getQuery());
        URL url = uri.toURL();
        System.out.println("URL: " + url);
    }
}
