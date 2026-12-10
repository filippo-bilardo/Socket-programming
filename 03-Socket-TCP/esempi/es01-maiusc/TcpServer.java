/**
 * Esempio di un semplice server TCP che riceve un messaggio da un client,
 * lo elabora e restituisce una risposta con il messaggio in maiuscolo.
 *
 * Protocollo: una sola riga di testo UTF-8 terminata da newline, una risposta,
 * poi il server termina (serve un solo client). Porta 8765.
 *
 * Compilo ed eseguo il server in background:
 * javac TcpServer.java && java TcpServer &
 *
 * Output atteso del server (dopo l'avvio di TcpClient):
 *   Server in ascolto sulla porta 8765...
 *   Connessione stabilita con il client!
 *   Messaggio ricevuto: Ciao dal client!
 *
 * Nota: le prime due righe compaiono soltanto DOPO la connessione del client,
 * perché vengono stampate nel corpo del try, cioè dopo accept().
 */
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.ServerSocket;
import java.net.Socket;

public class TcpServer {
    public static void main(String[] args) {
        // try-with-resources: le risorse vengono chiuse automaticamente, in ordine
        // inverso rispetto alla dichiarazione, anche in caso di eccezione.
        try (
            // Socket di ascolto (welcome socket) sulla porta 8765.
            ServerSocket serverSocket = new ServerSocket(8765);
            // accept() blocca finché un client non si connette e restituisce
            // il socket di connessione dedicato a quel client.
            Socket clientSocket = serverSocket.accept(); // Attende la connessione di un client
            // Lettore a righe sullo stream di ingresso; la codifica UTF-8 va
            // dichiarata esplicitamente per non dipendere dal sistema operativo.
            BufferedReader in = new BufferedReader(new InputStreamReader(clientSocket.getInputStream(), java.nio.charset.StandardCharsets.UTF_8));
            // autoFlush=true: println() invia subito la riga senza flush manuale.
            PrintWriter out = new PrintWriter(clientSocket.getOutputStream(), true, java.nio.charset.StandardCharsets.UTF_8)
        ) {
            System.out.println("Server in ascolto sulla porta 8765...");
            System.out.println("Connessione stabilita con il client!");
            // readLine() restituisce la riga senza il terminatore, oppure null
            // se il client ha chiuso la connessione senza inviare nulla (EOF).
            String message = in.readLine(); // Legge il messaggio dal client
            if (message == null) return;
            System.out.println("Messaggio ricevuto: " + message);
            // La risposta è a sua volta una riga: il client la legge con readLine().
            out.println("Risposta dal server: " + message.toUpperCase());
        } catch (IOException e) {
            // Per esempio: porta già in uso (BindException) o connessione interrotta.
            e.printStackTrace();
        }
    }
}
