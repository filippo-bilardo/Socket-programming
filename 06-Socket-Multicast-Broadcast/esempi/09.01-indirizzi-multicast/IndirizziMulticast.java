/**
 * Nome dell'Esempio: Indirizzi multicast e interfacce
 * Guida di Riferimento: 09-Concetti-Multicast.md
 *
 * Obiettivo: Classificare indirizzi IPv4/IPv6 (unicast, broadcast, multicast e ambito),
 * calcolare il MAC Ethernet a cui viene mappato un gruppo ed elencare le interfacce
 * che supportano il multicast. Non invia pacchetti: funziona anche senza rete.
 *
 * Spiegazione:
 * 1. InetAddress.isMulticastAddress() riconosce 224.0.0.0/4 (IPv4) e ff00::/8 (IPv6).
 * 2. I metodi isMCLinkLocal(), isMCSiteLocal(), isMCOrgLocal(), isMCGlobal() indicano l'ambito.
 * 3. Un gruppo IPv4 diventa il MAC 01:00:5e seguito dai 23 bit meno significativi
 *    dell'indirizzo: 32 gruppi diversi condividono lo stesso MAC.
 * 4. Un gruppo IPv6 diventa il MAC 33:33 seguito dagli ultimi 32 bit.
 * 5. NetworkInterface.supportsMulticast() dice su quali schede ha senso fare join.
 *
 * Compilazione: javac -encoding UTF-8 IndirizziMulticast.java
 * Avvio:
 *   java IndirizziMulticast                      (elenco predefinito di indirizzi)
 *   java IndirizziMulticast 239.1.2.3 ff02::fb   (indirizzi a scelta)
 *
 * Output atteso (estratto; la sezione interfacce dipende dal PC):
 *   Indirizzo         Tipo        Ambito                Categoria                         MAC Ethernet
 *   224.0.0.1         multicast   link-local            controllo rete locale (no TTL>1)  01:00:5e:00:00:01
 *   224.0.0.251       multicast   link-local            controllo rete locale (no TTL>1)  01:00:5e:00:00:fb
 *   239.255.0.1       multicast   site-local            ambito locale (RFC 2365)          01:00:5e:7f:00:01
 *   224.127.0.1       multicast   globale               multicast globale (ASM)           01:00:5e:7f:00:01
 *   192.168.1.10      unicast     -                     indirizzo privato (RFC 1918)      -
 *   ff02::1           multicast   link-local            IPv6 tutti i nodi del link        33:33:00:00:00:01
 *   ...
 *   ⚠️ Stesso MAC 01:00:5e:7f:00:01 per: 239.255.0.1, 224.127.0.1, 239.127.0.1
 *
 *   Interfacce attive con IPv4:
 *   lo       loopback=true  multicast=false IPv4=127.0.0.1
 *   eth0     loopback=false multicast=true  IPv4=192.168.1.20
 *
 * @author Socket Programming Course
 * @version 1.0
 */

import java.net.*;
import java.util.*;

public class IndirizziMulticast {

    // Indirizzi scelti per mostrare tutte le categorie trattate nella guida.
    private static final String[] PREDEFINITI = {
        "224.0.0.1",        // Tutti gli host del link (IGMP query)
        "224.0.0.22",       // Router IGMPv3
        "224.0.0.251",      // mDNS
        "224.0.1.1",        // NTP: controllo internetwork
        "232.1.2.3",        // Source-Specific Multicast
        "239.255.0.1",      // Gruppo usato negli esempi del corso
        "239.192.0.1",      // Ambito organizzazione
        "224.127.0.1",      // Collide sul MAC con 239.255.0.1
        "239.127.0.1",      // Idem
        "192.168.1.10",     // Unicast privato
        "255.255.255.255",  // Broadcast limitato
        "ff02::1",          // IPv6: tutti i nodi del link (sostituisce il broadcast)
        "ff02::fb",         // IPv6: mDNS
        "ff05::2",          // IPv6: tutti i router del sito
        "ff0e::101"         // IPv6: NTP globale
    };

    public static void main(String[] args) throws Exception {
        String[] input = args.length > 0 ? args : PREDEFINITI;

        // Raggruppa i gruppi per MAC, per mostrare le collisioni della mappatura a 23 bit.
        Map<String, List<String>> perMac = new LinkedHashMap<>();

        System.out.printf("%-17s %-11s %-21s %-33s %s%n", "Indirizzo", "Tipo", "Ambito", "Categoria", "MAC Ethernet");
        for (String testo : input) {
            // getByName non interroga il DNS se riceve un indirizzo letterale.
            InetAddress a = InetAddress.getByName(testo);
            String mac = macMulticast(a);
            System.out.printf("%-17s %-11s %-21s %-33s %s%n",
                    testo, tipo(a), ambito(a), categoria(a), mac);
            if (!mac.equals("-")) perMac.computeIfAbsent(mac, k -> new ArrayList<>()).add(testo);
        }

        for (Map.Entry<String, List<String>> e : perMac.entrySet()) {
            if (e.getValue().size() > 1)
                System.out.println("⚠️ Stesso MAC " + e.getKey() + " per: " + String.join(", ", e.getValue()));
        }

        System.out.println();
        System.out.println("Interfacce attive con IPv4:");
        for (NetworkInterface ni : Collections.list(NetworkInterface.getNetworkInterfaces())) {
            if (!ni.isUp()) continue; // Una scheda spenta non può ricevere né inviare
            List<String> ipv4 = new ArrayList<>();
            for (InetAddress ia : Collections.list(ni.getInetAddresses()))
                if (ia instanceof Inet4Address) ipv4.add(ia.getHostAddress());
            if (ipv4.isEmpty()) continue; // Gli esempi del corso usano solo IPv4
            System.out.printf("%-8s loopback=%-5b multicast=%-5b IPv4=%s%n",
                    ni.getName(), ni.isLoopback(), ni.supportsMulticast(), String.join(",", ipv4));
        }
    }

    // Tipo di indirizzo: multicast, broadcast limitato o unicast.
    static String tipo(InetAddress a) {
        if (a.isMulticastAddress()) return "multicast";
        if (a.getHostAddress().equals("255.255.255.255")) return "broadcast";
        return "unicast";
    }

    // Ambito secondo i metodi di InetAddress (validi solo per indirizzi multicast).
    static String ambito(InetAddress a) {
        if (!a.isMulticastAddress()) return "-";
        if (a.isMCNodeLocal()) return "interfaccia";
        if (a.isMCLinkLocal()) return "link-local";
        if (a.isMCSiteLocal()) return "site-local";
        if (a.isMCOrgLocal()) return "organizzazione";
        if (a.isMCGlobal()) return "globale";
        return "amministrativo";  // Es. 239.127.x.x: nessun metodo isMC* lo classifica
    }

    // Categoria IANA per IPv4 (RFC 5771, RFC 2365) e alcuni gruppi IPv6 noti.
    static String categoria(InetAddress a) {
        byte[] b = a.getAddress();
        if (a instanceof Inet4Address) {
            int o1 = b[0] & 0xff, o2 = b[1] & 0xff, o3 = b[2] & 0xff;
            if (!a.isMulticastAddress()) {
                if (o1 == 255) return "broadcast limitato";
                if (o1 == 10 || (o1 == 172 && o2 >= 16 && o2 <= 31) || (o1 == 192 && o2 == 168))
                    return "indirizzo privato (RFC 1918)";
                return "unicast";
            }
            if (o1 == 224 && o2 == 0 && o3 == 0) return "controllo rete locale (no TTL>1)";
            if (o1 == 224 && o2 == 0 && o3 == 1) return "controllo internetwork";
            if (o1 == 232) return "Source-Specific Multicast (SSM)";
            if (o1 == 233) return "GLOP (legato al numero AS)";
            if (o1 == 239 && o2 == 255) return "ambito locale (RFC 2365)";
            if (o1 == 239 && o2 >= 192 && o2 <= 195) return "ambito organizzazione (RFC 2365)";
            if (o1 == 239) return "amministrativo (RFC 2365)";
            return "multicast globale (ASM)";
        }
        if (!a.isMulticastAddress()) return "unicast IPv6";
        String s = a.getHostAddress();
        if (s.equals("ff02:0:0:0:0:0:0:1")) return "IPv6 tutti i nodi del link";
        if (s.equals("ff02:0:0:0:0:0:0:fb")) return "IPv6 mDNS";
        if (s.equals("ff05:0:0:0:0:0:0:2")) return "IPv6 tutti i router del sito";
        return "multicast IPv6";
    }

    // Mappatura del gruppo sul MAC Ethernet di destinazione (RFC 1112 per IPv4, RFC 2464 per IPv6).
    static String macMulticast(InetAddress a) {
        if (!a.isMulticastAddress()) return "-";
        byte[] b = a.getAddress();
        if (a instanceof Inet4Address) {
            // 01:00:5e + bit 0 a zero + 23 bit bassi del gruppo: i 5 bit alti del secondo ottetto vanno persi.
            return String.format("01:00:5e:%02x:%02x:%02x", b[1] & 0x7f, b[2] & 0xff, b[3] & 0xff);
        }
        // 33:33 + ultimi 32 bit dell'indirizzo IPv6.
        return String.format("33:33:%02x:%02x:%02x:%02x", b[12] & 0xff, b[13] & 0xff, b[14] & 0xff, b[15] & 0xff);
    }
}
