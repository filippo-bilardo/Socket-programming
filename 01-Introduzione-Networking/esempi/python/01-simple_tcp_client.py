# Esempio 01: Client TCP Semplice in Python (da usare con 01-simple_tcp_server.py)
# Questo programma implementa un client TCP che si connette a un server,
# invia un messaggio e riceve una risposta. 
# (c) Filippo Bilardo
# versione 1.0 - 19/09/26 - versione iniziale

import socket  # Modulo per la programmazione socket

# 1. Creazione del socket TCP per il client
# AF_INET: Per indirizzi IPv4
# SOCK_STREAM: Per connessione TCP affidabile
client_socket = socket.socket(socket.AF_INET, socket.SOCK_STREAM)

# 2. Connessione al server
# Specifica l'indirizzo IP (o hostname) e la porta del server
server_address = ('localhost', 12345)
client_socket.connect(server_address)
print("Connessione al server stabilita con successo")

# 3. Invio di un messaggio al server
# sendall() richiede dati in formato bytes, quindi codifichiamo la stringa;
# a differenza di send() garantisce che vengano inviati tutti i byte
message = "Hello, Server!"
client_socket.sendall(message.encode())
#client_socket.sendall(b"Hello, Server!")
print(f"Messaggio inviato al server: {message}")

# 4. Ricezione della risposta dal server
# recv() riceve fino a 1024 byte; se la risposta è più lunga, potrebbe richiedere multiple chiamate
response = client_socket.recv(1024)
print(f"Risposta ricevuta dal server: {response.decode()}")
#print(f"Received from server: {response}")

# 5. Chiusura della connessione
# È essenziale chiudere il socket per liberare risorse di rete
client_socket.close()
print("Connessione chiusa")