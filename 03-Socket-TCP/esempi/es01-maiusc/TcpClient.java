/**
 * Esempio di un semplice client TCP che si connette a un server,
 * invia un messaggio, e riceve una risposta.
 *
 * Protocollo: una riga UTF-8 inviata, una riga di risposta letta. Porta 8765.
 * Avviare prima TcpServer (Java) oppure TcpServer.js (Node.js).
 *
 * Compilo ed eseguo il client:
 * javac TcpClient.java && java TcpClient
 *
 * Output atteso del client:
 *   Risposta dal server: Risposta dal server: CIAO DAL CLIENT!
 *
 * Il prefisso compare due volte perché il server lo inserisce già nella sua
 * risposta e il client lo aggiunge di nuovo quando la stampa.
 */
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;

public class TcpClient {
    public static void main(String[] args) {
        // Il costruttore Socket(host, porta) risolve il nome ed esegue subito
        // il three-way handshake TCP; il try-with-resources chiude il socket.
        try (Socket socket = new Socket("localhost", 8765)) {
            // Gli stream ottenuti dal socket vengono chiusi insieme al socket.
            PrintWriter out = new PrintWriter(socket.getOutputStream(), true, java.nio.charset.StandardCharsets.UTF_8);
            BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream(), java.nio.charset.StandardCharsets.UTF_8));

            // println aggiunge il newline che delimita il messaggio (framing a righe).
            out.println("Ciao dal client!");
            // Bloccante: attende una riga completa oppure null se il server chiude.
            String response = in.readLine();
            System.out.println("Risposta dal server: " + response);
        } catch (IOException e) {
            // Per esempio ConnectException se il server non è in ascolto.
            e.printStackTrace();
        }
    }
}
