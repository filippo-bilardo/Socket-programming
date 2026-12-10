/**
 * Lettura dati multi riga provenienti dal client
 * da testare con curl oppure con un browser web
 * 
 * cd /home/git-projects/TPSIT_3/B-ES01-03-HelloServer
 *  
 * javac TcpServer.java
 * java TcpServer
 * 
 * (c) Filippo Bilardo
 * version: 1.1 - 18/10/25 - aggiunta commenti
 */

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.ServerSocket;
import java.net.Socket;

public class TcpServer {
	public static void main(String[] args) throws Exception {
		
		int serverPort=2223;
		String clientMsg = "";
		
		try {			 
			// Creazione del socket sul server e ascolto sulla porta
			ServerSocket serverSocket = new ServerSocket(serverPort);
			System.out.println("Server: in ascolto sulla porta " + serverPort);

			// Attesa della connessione con il client
			System.out.println("Attesa ricezione dati dal client ....................... \n");
			Socket clientSocket = serverSocket.accept();
			
			// Create output stream to write data
            PrintWriter outStream = new PrintWriter(new java.io.OutputStreamWriter(clientSocket.getOutputStream(), java.nio.charset.StandardCharsets.UTF_8), true);   
			// Create input stream to read data from socket
			BufferedReader inStream = new BufferedReader(new InputStreamReader(clientSocket.getInputStream(), java.nio.charset.StandardCharsets.UTF_8));

            // Ciclo di ricezione dal client e echo
			//Lettura dati dal client un righa alla volta    
            while ((clientMsg=inStream.readLine()) != null) {
				//Riga di dati ricevuta dal client
				System.out.println(clientMsg);	
				
				//Invio echo dati su stream di rete
				//System.out.println("Server: invio messaggio "    + clientMsg );
                outStream.println(clientMsg);    
			}  

			System.out.println("\n....................... Fine ricezione dati\n");

			// Close resources
			serverSocket.close();
			clientSocket.close();
			inStream.close();
			outStream.close();

		} catch (Exception e) {
			System.out.println(e);
		}
	}
}
