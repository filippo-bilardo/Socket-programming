/**
 * Esempio di utilizzo avanzato del PortScannerMultithread
 * 
 * Questo file mostra come integrare il port scanner in altre applicazioni
 * e come personalizzare il comportamento per esigenze specifiche.
 *
 * Gli host usati negli esempi sono localhost, un PC del laboratorio
 * (es. 192.168.1.100, da sostituire con quello indicato dal docente) e
 * scanme.nmap.org: non scansionare host di terzi senza autorizzazione.
 *
 * Output atteso: solo testo descrittivo (comandi suggeriti e consigli),
 * il programma non esegue scansioni.
 */

public class PortScannerExample {
    
    public static void main(String[] args) {
        System.out.println("🚀 ESEMPI UTILIZZO PORT SCANNER MULTITHREAD");
        System.out.println("=" .repeat(50));
        
        // Esempio 1: Scansione porte comuni web
        System.out.println("\n📝 Esempio 1: Porte comuni web");
        System.out.println("Comando: java PortScannerMultithread localhost 80 443 10");
        System.out.println("Scopo: Verificare se un server web locale è attivo");
        
        // Esempio 2: Scansione database comuni  
        System.out.println("\n📝 Esempio 2: Porte database comuni");
        System.out.println("Comando: java PortScannerMultithread 192.168.1.100 3306 3306 1");
        System.out.println("Scopo: Verificare se MySQL è in ascolto");
        System.out.println("Altre porte DB: 5432 (PostgreSQL), 27017 (MongoDB), 6379 (Redis)");
        
        // Esempio 3: Scansione servizi SSH/Telnet
        System.out.println("\n📝 Esempio 3: Servizi di amministrazione");
        System.out.println("Comando: java PortScannerMultithread scanme.nmap.org 22 23 5");
        System.out.println("Scopo: Verificare servizi SSH/Telnet su un host di prova autorizzato");
        
        // Esempio 4: Scansione range applicazioni web
        System.out.println("\n📝 Esempio 4: Range applicazioni web");
        System.out.println("Comando: java PortScannerMultithread localhost 8000 8100 50");
        System.out.println("Scopo: Trovare applicazioni di sviluppo in ascolto");
        
        // Esempio 5: Scansione veloce rete locale
        System.out.println("\n📝 Esempio 5: Servizi di un PC del laboratorio");
        System.out.println("Comando: java PortScannerMultithread 192.168.1.100 1 1000 100");
        System.out.println("Scopo: Scoprire i servizi del PC indicato dal docente");
        
        // Esempio 6: Test sicurezza (porte privilegiate)
        System.out.println("\n📝 Esempio 6: Audit porte privilegiate");
        System.out.println("Comando: java PortScannerMultithread localhost 1 1024 200");
        System.out.println("Scopo: Audit delle porte privilegiate del proprio PC");
        
        System.out.println("\n" + "=" .repeat(50));
        System.out.println("💡 SUGGERIMENTI:");
        System.out.println("• Usa meno thread per host remoti (50-100)");
        System.out.println("• Usa più thread per localhost (100-300)");
        System.out.println("• Range piccoli per test rapidi");
        System.out.println("• Range completi per audit di sicurezza");
        System.out.println("• Scansiona solo host propri o con autorizzazione esplicita");
    }
    
    /**
     * Metodo helper per comuni combinazioni host/porta
     */
    public static void scanCommonServices(String host) {
        System.out.println("🔍 Scansione servizi comuni su: " + host);
        
        // Porte web comuni
        runScan(host, 80, 80, "HTTP");
        runScan(host, 443, 443, "HTTPS");
        runScan(host, 8080, 8080, "HTTP-Alt");
        
        // Servizi amministrazione
        runScan(host, 22, 22, "SSH");
        runScan(host, 23, 23, "Telnet");
        
        // Database comuni
        runScan(host, 3306, 3306, "MySQL");
        runScan(host, 5432, 5432, "PostgreSQL");
        
        // Email
        runScan(host, 25, 25, "SMTP");
        runScan(host, 110, 110, "POP3");
        runScan(host, 143, 143, "IMAP");
    }
    
    private static void runScan(String host, int port, int endPort, String service) {
        System.out.printf("Testando %s (%d): ", service, port);
        // Qui potresti integrare direttamente la logica del scanner
        // o chiamare il programma principale
        System.out.println("java PortScannerMultithread " + host + " " + port + " " + endPort + " 1");
    }
}