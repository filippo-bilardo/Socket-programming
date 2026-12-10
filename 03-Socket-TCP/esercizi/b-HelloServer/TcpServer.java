/**
 * Esempio b: server HTTP didattico GET/HEAD, da provare con browser o curl.
 *
 * Una richiesta per connessione, un client alla volta, ascolto solo sul
 * loopback 127.0.0.1. Porta predefinita 2223 (primo argomento per cambiarla).
 *
 * Avvio: java TcpServer
 *
 * Output atteso di "curl -i http://127.0.0.1:2223/":
 *   HTTP/1.1 200 OK
 *   Content-Type: text/plain; charset=utf-8
 *   Content-Length: 23
 *   Connection: close
 *
 *   Hello from TCP Server!
 *
 * Con "curl -i -X POST http://127.0.0.1:2223/" la status line diventa
 * "HTTP/1.1 405 Method Not Allowed", compare l'header "Allow: GET, HEAD"
 * e il corpo è "Metodo non supportato.". Con HEAD (curl -I) gli header sono
 * quelli di GET ma il corpo non viene inviato.
 *
 * Output atteso del server per la richiesta GET di curl:
 *   Server HTTP in ascolto su http://127.0.0.1:2223
 *   Richiesta: GET / HTTP/1.1
 *   Host: 127.0.0.1:2223
 *   User-Agent: curl/7.81.0
 *   Accept: * / *          (senza spazi; la versione di curl può variare)
 */
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

public class TcpServer {
    public static void main(String[] args) throws IOException {
        int port = args.length > 0 ? Integer.parseInt(args[0]) : 2223;
        // Costruttore (porta, backlog, indirizzo locale): il bind su 127.0.0.1
        // rende il server raggiungibile solo dallo stesso computer.
        try (ServerSocket server = new ServerSocket(
                port, 50, InetAddress.getByName("127.0.0.1"))) {
            System.out.println("Server HTTP in ascolto su http://127.0.0.1:" + port);
            while (true) { // Server iterativo: una connessione alla volta.
                try (Socket client = server.accept()) {
                    // Un client che non invia la richiesta non blocca il server per sempre.
                    client.setSoTimeout(5000);
                    handleRequest(client);
                } catch (IOException error) {
                    // L'errore di un client non arresta il server.
                    System.err.println("Errore richiesta: " + error.getMessage());
                }
            }
        }
    }

    private static void handleRequest(Socket client) throws IOException {
        // Gli header HTTP sono testo ASCII; ISO-8859-1 mappa ogni byte in un carattere.
        BufferedReader input = new BufferedReader(new InputStreamReader(
                client.getInputStream(), StandardCharsets.ISO_8859_1));
        // Prima riga = request line, per esempio "GET / HTTP/1.1".
        String requestLine = input.readLine();
        if (requestLine == null) {
            return; // Connessione chiusa senza richiesta.
        }
        System.out.println("Richiesta: " + requestLine);
        // Gli header terminano con una riga vuota (CRLF CRLF).
        String line;
        while ((line = input.readLine()) != null && !line.isEmpty()) {
            System.out.println(line);
        }
        if (line == null) {
            return; // Header incompleti: il client ha chiuso.
        }

        // Il metodo è la prima parola della request line.
        String method = requestLine.split(" ", 2)[0];
        boolean supported = method.equals("GET") || method.equals("HEAD");
        // Il corpo è convertito in byte PRIMA di calcolare Content-Length:
        // la lunghezza HTTP si misura in byte, non in caratteri.
        byte[] body = (supported ? "Hello from TCP Server!\n" : "Metodo non supportato.\n")
                .getBytes(StandardCharsets.UTF_8);
        // Status line + header, ciascuno terminato da CRLF, più una riga vuota finale.
        String headers = "HTTP/1.1 " + (supported ? "200 OK" : "405 Method Not Allowed") + "\r\n"
                + "Content-Type: text/plain; charset=utf-8\r\n"
                + "Content-Length: " + body.length + "\r\n"
                + (supported ? "" : "Allow: GET, HEAD\r\n")
                + "Connection: close\r\n\r\n";
        OutputStream output = client.getOutputStream();
        output.write(headers.getBytes(StandardCharsets.US_ASCII));
        if (!method.equals("HEAD")) {
            output.write(body); // HEAD: stessi header di GET ma nessun corpo.
        }
        output.flush();
    }
}
