package it.esercizio;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;

public class Server {
    private static final int PORTA = 3000;

    public static void main(String[] args) {
        try (ServerSocket server = new ServerSocket(PORTA)) {
            System.out.println("Server in ascolto sulla porta " + PORTA);

            while (true) {
                try (Socket socket = server.accept()) {
                    new GestoreConnessione(socket).gestisci();
                } catch (IOException e) {
                    System.err.println("Errore nella connessione: " + e.getMessage());
                }
            }
        } catch (IOException e) {
            System.err.println("Impossibile avviare il server: " + e.getMessage());
        }
    }
}
