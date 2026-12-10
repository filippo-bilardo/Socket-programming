/**
 * Nome dell'Esempio: Indirizzi di broadcast delle interfacce
 * Guida di Riferimento: 11-Broadcast-Networking.md
 *
 * Obiettivo: Mostrare, per ogni scheda IPv4 attiva, indirizzo, prefisso, indirizzo di rete
 * e broadcast diretto; calcolare il broadcast di un CIDR passato da riga di comando.
 * Non invia pacchetti.
 *
 * Spiegazione:
 * 1. NetworkInterface.getInterfaceAddresses() restituisce oggetti InterfaceAddress con
 *    indirizzo, lunghezza del prefisso e broadcast calcolato dal sistema (getBroadcast()).
 * 2. Il broadcast diretto si ottiene mettendo a 1 tutti i bit host: indirizzo | ~maschera.
 * 3. Con /31 e /32 non esiste un broadcast (RFC 3021): getBroadcast() restituisce null.
 *
 * Compilazione: javac -encoding UTF-8 BroadcastAddresses.java
 * Avvio:
 *   java BroadcastAddresses
 *   java BroadcastAddresses 192.168.10.20/25 10.1.2.3/16 172.16.5.9/30
 *
 * Output atteso (le interfacce dipendono dal PC):
 *   Interfaccia  Indirizzo/prefisso   Rete              Broadcast         Host utilizzabili
 *   eth0         192.168.1.20/24      192.168.1.0       192.168.1.255     254
 *   lo           127.0.0.1/8          127.0.0.0         (nessuno)         16777214
 * Sul loopback Linux non assegna un broadcast: getBroadcast() restituisce null.
 *
 *   CIDR richiesto       Rete              Broadcast         Host utilizzabili
 *   192.168.10.20/25     192.168.10.0      192.168.10.127    126
 *   10.1.2.3/16          10.1.0.0          10.1.255.255      65534
 *   172.16.5.9/30        172.16.5.8        172.16.5.11       2
 *
 * @author Socket Programming Course
 * @version 1.0
 */

import java.net.*;
import java.util.Collections;

public class BroadcastAddresses {

    public static void main(String[] args) throws Exception {
        if (args.length == 0) {
            System.out.printf("%-12s %-20s %-17s %-17s %s%n", "Interfaccia", "Indirizzo/prefisso", "Rete", "Broadcast", "Host utilizzabili");
            for (NetworkInterface ni : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!ni.isUp()) continue;
                for (InterfaceAddress ia : ni.getInterfaceAddresses()) {
                    if (!(ia.getAddress() instanceof Inet4Address)) continue;   // Il broadcast esiste solo in IPv4
                    int prefix = ia.getNetworkPrefixLength();
                    InetAddress bcast = ia.getBroadcast();                     // Calcolato dal sistema operativo
                    System.out.printf("%-12s %-20s %-17s %-17s %s%n", ni.getName(),
                            ia.getAddress().getHostAddress() + "/" + prefix,
                            toIp(network(toInt(ia.getAddress()), prefix)),
                            bcast == null ? "(nessuno)" : bcast.getHostAddress(),
                            hosts(prefix));
                }
            }
        } else {
            System.out.printf("%-20s %-17s %-17s %s%n", "CIDR richiesto", "Rete", "Broadcast", "Host utilizzabili");
            for (String cidr : args) {
                String[] p = cidr.split("/");
                int ip = toInt(InetAddress.getByName(p[0]));
                int prefix = Integer.parseInt(p[1]);
                if (prefix < 0 || prefix > 32) throw new IllegalArgumentException("Prefisso 0..32: " + cidr);
                System.out.printf("%-20s %-17s %-17s %s%n", cidr, toIp(network(ip, prefix)),
                        prefix >= 31 ? "(nessuno)" : toIp(broadcast(ip, prefix)), hosts(prefix));
            }
        }
    }

    // Maschera di rete: i primi "prefix" bit a 1. Il caso 0 evita lo shift di 32 posizioni.
    static int mask(int prefix) { return prefix == 0 ? 0 : -1 << (32 - prefix); }

    // Indirizzo di rete: bit host a 0.
    static int network(int ip, int prefix) { return ip & mask(prefix); }

    // Broadcast diretto: bit host a 1.
    static int broadcast(int ip, int prefix) { return ip | ~mask(prefix); }

    // Host utilizzabili: 2^(32-prefix) - 2 (rete e broadcast); /31 ne ha 2, /32 uno solo.
    static long hosts(int prefix) {
        if (prefix == 32) return 1;
        if (prefix == 31) return 2;
        return (1L << (32 - prefix)) - 2;
    }

    static int toInt(InetAddress a) {
        byte[] b = a.getAddress();
        return ((b[0] & 0xff) << 24) | ((b[1] & 0xff) << 16) | ((b[2] & 0xff) << 8) | (b[3] & 0xff);
    }

    static String toIp(int v) {
        return ((v >>> 24) & 0xff) + "." + ((v >>> 16) & 0xff) + "." + ((v >>> 8) & 0xff) + "." + (v & 0xff);
    }
}
