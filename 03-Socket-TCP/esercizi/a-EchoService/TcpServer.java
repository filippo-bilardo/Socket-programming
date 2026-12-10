/**
 * Server dell'esempio a: una sessione con framing binario Java.
 *
 * Protocollo: ogni messaggio è scritto con DataOutputStream.writeUTF
 * (2 byte di lunghezza + testo in UTF modificato) e letto con readUTF.
 * Il server risponde "Echo from server : <messaggio>"; dopo "quit" termina.
 * Porta predefinita 8765, modificabile con il primo argomento.
 *
 * Avvio: java TcpServer            oppure  java TcpServer 8766
 *
 * Output atteso del server (client che invia "Ciao", una riga vuota e "quit"):
 *   Server in ascolto sulla porta 8765
 *   Ricevuto: Ciao
 *   Ricevuto:
 *   Ricevuto: quit
 * Se il client chiude senza inviare quit compare invece:
 *   Client disconnesso senza inviare quit.
 */
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;

public class TcpServer {
    public static void main(String[] args) {
        int serverPort = args.length > 0 ? Integer.parseInt(args[0]) : 8765;
        // Il ServerSocket è chiuso automaticamente alla fine del blocco.
        try (ServerSocket server = new ServerSocket(serverPort)) {
            System.out.println("Server in ascolto sulla porta " + serverPort);
            // Un solo client: accept() viene chiamato una volta (server non iterativo).
            try (Socket client = server.accept();
                 DataInputStream input = new DataInputStream(client.getInputStream());
                 DataOutputStream output = new DataOutputStream(client.getOutputStream())) {
                while (true) {
                    // readUTF legge prima la lunghezza e poi esattamente quei byte:
                    // il framing garantisce che si riceva il messaggio completo.
                    // Se il client chiude, readUTF lancia EOFException.
                    String message = input.readUTF();
                    System.out.println("Ricevuto: " + message);
                    output.writeUTF("Echo from server : " + message);
                    output.flush(); // Invia subito la risposta, senza attendere altri dati.
                    if (message.equals("quit")) {
                        break; // Anche quit riceve l'echo, poi la sessione termina.
                    }
                }
            }
        } catch (EOFException error) {
            // Chiusura del client senza quit: fine stream durante readUTF.
            System.out.println("Client disconnesso senza inviare quit.");
        } catch (IOException error) {
            // Per esempio porta occupata (BindException) o connessione resettata.
            System.err.println("Errore server: " + error.getMessage());
        }
    }
}
