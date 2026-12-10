/**
 * Nome dell'Esempio: MulticastSupport (utility condivisa)
 * Guida di Riferimento: 10-Socket-Multicast-Java.md
 *
 * Obiettivo: Raccogliere in un solo punto le operazioni ripetitive del multicast IPv4:
 * validare il gruppo, scegliere l'interfaccia di rete e preparare un socket ricevitore.
 *
 * Spiegazione:
 * 1. group() accetta solo gruppi IPv4 (224.0.0.0/4): un indirizzo unicast non è un gruppo.
 * 2. networkInterface() sceglie la scheda in quest'ordine:
 *    a) variabile d'ambiente MULTICAST_IFACE con l'IPv4 della scheda (es. 192.168.1.20);
 *    b) la scheda usata dalla route predefinita, scoperta con un DatagramSocket "connesso"
 *       (connect su UDP non invia pacchetti: chiede solo al sistema quale IP locale userebbe);
 *    c) la prima scheda attiva, non loopback, non punto-punto (VPN), con IPv4 e multicast.
 * 3. receiver() crea il socket non associato, abilita SO_REUSEADDR prima del bind, fa bind
 *    sulla porta e join del gruppo sull'interfaccia scelta.
 *
 * È una classe senza main: si compila insieme agli altri file della cartella.
 * Nelle altre cartelle del modulo ne trovi una copia identica, perché gli esempi non usano package.
 *
 * @author Socket Programming Course
 * @version 1.0
 */

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.*;
import java.util.Collections;

public final class MulticastSupport {

    private MulticastSupport() { }

    /** Converte e valida un gruppo multicast IPv4. */
    public static InetAddress group(String value) throws IOException {
        InetAddress group = InetAddress.getByName(value);
        // 224.0.0.0 è riservato (indirizzo base) e non identifica un gruppo utilizzabile.
        if (!(group instanceof Inet4Address) || !group.isMulticastAddress() || value.equals("224.0.0.0"))
            throw new IOException("Richiesto un gruppo multicast IPv4 valido (224.0.0.1 - 239.255.255.255): " + value);
        return group;
    }

    /** Sceglie l'interfaccia per join e invio. Vedi i punti a), b), c) nell'intestazione. */
    public static NetworkInterface networkInterface() throws IOException {
        // a) Scelta esplicita: contiene l'IPv4 della scheda locale, non l'indirizzo del gruppo.
        String selected = System.getenv("MULTICAST_IFACE");
        if (selected != null && !selected.isBlank()) {
            NetworkInterface ni = NetworkInterface.getByInetAddress(InetAddress.getByName(selected.trim()));
            // Il loopback è ammesso solo se scelto esplicitamente, per prove sul singolo PC.
            if (ni == null || !ni.isUp() || (!ni.supportsMulticast() && !ni.isLoopback()))
                throw new IOException("MULTICAST_IFACE=" + selected + " non corrisponde a una scheda attiva con multicast");
            return ni;
        }

        // b) Scheda della route predefinita: nessun pacchetto viene spedito verso 192.0.2.1
        //    (indirizzo di documentazione, RFC 5737); serve solo a far scegliere l'IP locale al sistema.
        try (DatagramSocket probe = new DatagramSocket()) {
            probe.connect(InetAddress.getByName("192.0.2.1"), 9);
            InetAddress local = probe.getLocalAddress();
            NetworkInterface ni = local.isAnyLocalAddress() ? null : NetworkInterface.getByInetAddress(local);
            if (ni != null && usable(ni)) return ni;
        } catch (IOException | UncheckedIOException ignored) {
            // PC senza route predefinita (offline): si passa al punto c).
        }

        // c) Prima scheda adatta nell'elenco del sistema.
        for (NetworkInterface ni : Collections.list(NetworkInterface.getNetworkInterfaces()))
            if (usable(ni)) return ni;

        throw new IOException("Nessuna interfaccia IPv4 multicast attiva: imposta MULTICAST_IFACE");
    }

    // Scheda attiva, non loopback, non punto-punto (tipico delle VPN), con multicast e almeno un IPv4.
    private static boolean usable(NetworkInterface ni) throws SocketException {
        if (!ni.isUp() || ni.isLoopback() || ni.isPointToPoint() || !ni.supportsMulticast()) return false;
        for (InetAddress a : Collections.list(ni.getInetAddresses()))
            if (a instanceof Inet4Address) return true;
        return false;
    }

    /** Primo indirizzo IPv4 della scheda, utile per i messaggi a video. */
    public static String ipv4(NetworkInterface ni) {
        for (InetAddress a : Collections.list(ni.getInetAddresses()))
            if (a instanceof Inet4Address) return a.getHostAddress();
        return "?";
    }

    /** Crea un ricevitore: riuso della porta, bind, interfaccia, loopback e join del gruppo. */
    public static MulticastSocket receiver(InetAddress group, int port, NetworkInterface ni) throws IOException {
        // Costruttore con null: il socket nasce non associato, così SO_REUSEADDR si imposta prima del bind.
        MulticastSocket socket = new MulticastSocket(null);
        try {
            socket.setReuseAddress(true);                       // Più ricevitori sulla stessa porta e sullo stesso PC
            socket.bind(new InetSocketAddress(port));           // Wildcard 0.0.0.0: riceve i datagrammi diretti al gruppo
            socket.setNetworkInterface(ni);                     // Interfaccia per gli eventuali invii da questo socket
            socket.setOption(StandardSocketOptions.IP_MULTICAST_LOOP, true);
            socket.joinGroup(new InetSocketAddress(group, port), ni); // Il sistema invia un IGMP Membership Report
            return socket;
        } catch (IOException | RuntimeException e) {
            socket.close(); // Non lasciare aperto un socket configurato a metà
            throw e;
        }
    }
}
