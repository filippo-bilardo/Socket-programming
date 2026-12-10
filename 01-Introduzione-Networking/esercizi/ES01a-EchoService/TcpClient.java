/**
 * Semplice TCP Client in Java
 * 
 * javac TcpClient.java && java TcpClient 
 * 
 * author: Filippo Bilardo
 * version: 1.1 - 18/10/25 - aggiunta commenti
 */

import java.io.BufferedReader;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.InputStreamReader;
import java.net.Socket;
//import java.util.Scanner;

public class TcpClient {
	public static void main(String[] args) throws Exception {
		
		String serverAddress="127.0.0.1";  // localhost
		int serverPort=8765;
		String clientMsg = "";
		String serverMsg;
		
		try {
			// Create connection to server socket
			System.out.print("Client: Connessione al server=" + serverAddress + ":" + serverPort + " ... ");
			// Create a socket to connect to the server
			Socket socket = new Socket(serverAddress, serverPort); 
			System.out.println("Connected");

			// Create input and output streams to read/write data
			// Input stream tramite la classe java Scanner per i dati inseriti dall'utente 
			BufferedReader inUserStream = new BufferedReader(new InputStreamReader(System.in, java.nio.charset.StandardCharsets.UTF_8));
			//Scanner scanner = new Scanner(System.in);
			// Input stream per i dati provenienti dal socket 
			DataInputStream inSocketStream = new DataInputStream(socket.getInputStream());
			// Output stream 
			DataOutputStream outSocketStream = new DataOutputStream(socket.getOutputStream());
			
			while (!clientMsg.equals("quit")) {
				// Prompt user to enter some text or 'quit'
				System.out.print("Client: inserisci il messaggio da inviare> ");
				//clientMsg = scanner.nextLine();
				clientMsg = inUserStream.readLine();

				// Send the entered text to server
				System.out.println("Client: invio il messaggio: " + clientMsg);
				outSocketStream.writeUTF(clientMsg);
				outSocketStream.flush();

				// Read data from socket input stream
				serverMsg = inSocketStream.readUTF();
				System.out.println("Client: ricevuto il messaggio: " + serverMsg);
			}

			// Close resources
			outSocketStream.close();
			inSocketStream.close();
			inUserStream.close();
			socket.close();
			//scanner.close();			
		} catch (Exception e) {
			System.out.println(e);
		}
	}
}
