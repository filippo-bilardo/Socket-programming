/**
 * Client dell'esempio a: protocollo binario Java writeUTF/readUTF.
 *
 * Legge righe dalla tastiera, le invia al server con writeUTF e stampa la
 * risposta letta con readUTF. "quit" o EOF da tastiera (Ctrl+D / Ctrl+Z)
 * terminano il client.
 *
 * Avvio: java TcpClient                 (127.0.0.1:8765)
 *        java TcpClient 127.0.0.1 8766  (host e porta espliciti)
 *
 * Output atteso (input: "Ciao", riga vuota, "quit"):
 *   Client connesso a 127.0.0.1:8765
 *   Messaggio (quit per uscire)> Ciao
 *   Echo from server : Ciao
 *   Messaggio (quit per uscire)>
 *   Echo from server :
 *   Messaggio (quit per uscire)> quit
 *   Echo from server : quit
 * Se il server non è avviato:
 *   Errore client: Connection refused
 */
import java.io.BufferedReader;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

public class TcpClient {
    public static void main(String[] args) {
        String serverAddress = args.length > 0 ? args[0] : "127.0.0.1";
        int serverPort = args.length > 1 ? Integer.parseInt(args[1]) : 8765;

        // Socket non ancora connesso: permette di impostare un timeout di connessione.
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(serverAddress, serverPort), 5000); // max 5 s per l'handshake
            socket.setSoTimeout(10000); // ogni lettura dal socket attende al massimo 10 s
            try (DataInputStream input = new DataInputStream(socket.getInputStream());
                 DataOutputStream output = new DataOutputStream(socket.getOutputStream());
                 // La tastiera è letta come testo UTF-8, indipendente dal framing di rete.
                 BufferedReader keyboard = new BufferedReader(
                         new InputStreamReader(System.in, StandardCharsets.UTF_8))) {
                System.out.println("Client connesso a " + serverAddress + ":" + serverPort);
                while (true) {
                    System.out.print("Messaggio (quit per uscire)> ");
                    String message = keyboard.readLine();
                    if (message == null) {
                        break; // EOF da tastiera: non inviare null a writeUTF.
                    }
                    output.writeUTF(message); // lunghezza (2 byte) + testo
                    output.flush();
                    // Risposta: stesso framing usato dal server.
                    System.out.println(input.readUTF());
                    if (message.equals("quit")) {
                        break;
                    }
                }
            }
        } catch (EOFException error) {
            // Il server ha chiuso mentre il client attendeva una risposta.
            System.err.println("Il server ha chiuso la connessione.");
        } catch (IOException error) {
            // ConnectException, SocketTimeoutException (10 s senza risposta), ecc.
            System.err.println("Errore client: " + error.getMessage());
        }
    }
}
