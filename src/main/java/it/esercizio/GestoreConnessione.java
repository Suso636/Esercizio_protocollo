package it.esercizio;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

public class GestoreConnessione {
    private static final String VERSIONE = "ARCH/1.0";

    private static final String[][] TIPI = {
            {"txt", "text/plain; charset=utf-8"},
            {"md", "text/markdown; charset=utf-8"},
            {"csv", "text/csv; charset=utf-8"}
    };

    public static void gestisci(Socket socket) throws IOException {
        BufferedReader in = new BufferedReader(
                new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));

        PrintWriter out = new PrintWriter(
                new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8),
                true);

        String richiesta = in.readLine();

        if (richiesta == null) {
            return;
        }

        System.out.println("Richiesta ricevuta: " + richiesta);

        String pulita = richiesta.trim();
        String[] parti = pulita.isEmpty() ? new String[0] : pulita.split("\\s+");

        // 1. La richiesta deve avere esattamente tre parti.
        if (parti.length != 3) {
            inviaRisposta(out, "400 Bad Request", "text/plain; charset=utf-8",
                    "Richiesta non valida.");
            return;
        }

        // 2. La risorsa deve iniziare con /.
        if (!parti[1].startsWith("/")) {
            inviaRisposta(out, "400 Bad Request", "text/plain; charset=utf-8",
                    "Risorsa non valida.");
            return;
        }

        // 3. La versione deve iniziare con ARCH/.
        if (!parti[2].startsWith("ARCH/")) {
            inviaRisposta(out, "400 Bad Request", "text/plain; charset=utf-8",
                    "Versione del protocollo non valida.");
            return;
        }

        // 4. La versione deve essere supportata.
        if (!parti[2].equals(VERSIONE)) {
            inviaRisposta(out, "505 Version Not Supported", "text/plain; charset=utf-8",
                    "Versione del protocollo non supportata.");
            return;
        }

        // 5. Il comando deve essere LEGGI.
        if (!parti[0].equals("LEGGI")) {
            inviaRisposta(out, "501 Not Implemented", "text/plain; charset=utf-8",
                    "Comando non supportato.");
            return;
        }

        // Rimuove la / iniziale prima di controllare il nome.
        String nome = parti[1].substring(1);

        if (!nomeValido(nome)) {
            inviaRisposta(out, "400 Bad Request", "text/plain; charset=utf-8",
                    "Richiesta non valida.");
            return;
        }

        File cartella = new File("documenti");
        File file = null;
        String tipoMime = null;

        for (String[] tipo : TIPI) {
            File candidato = new File(cartella, nome + "." + tipo[0]);

            System.out.println("Cerco il file qui: " + candidato.getAbsolutePath());

            if (candidato.isFile()) {
                file = candidato;
                tipoMime = tipo[1];
                break;
            }
        }

        if (file == null) {
            inviaRisposta(out, "404 Not Found", "text/plain; charset=utf-8",
                    "Il file \"" + nome + "\" non esiste.");
            return;
        }

        try {
            byte[] dati = Files.readAllBytes(file.toPath());
            String contenuto = new String(dati, StandardCharsets.UTF_8);

            inviaRisposta(out, "200 OK", tipoMime, contenuto);
        } catch (IOException e) {
            System.err.println("Impossibile leggere il file: " + e.getMessage());

            inviaRisposta(out, "500 Internal Server Error",
                    "text/plain; charset=utf-8",
                    "Errore durante la lettura del file.");
        }
    }

    private static boolean nomeValido(String nome) {
        return !nome.isEmpty()
                && !nome.contains(".")
                && !nome.contains(" ")
                && !nome.contains("/")
                && !nome.contains("\\");
    }

    private static void inviaRisposta(
            PrintWriter out, String stato, String tipoMime, String contenuto) {

        byte[] dati = contenuto.getBytes(StandardCharsets.UTF_8);

        out.println(VERSIONE + " " + stato);
        out.println("Content-Type: " + tipoMime);
        out.println("Content-Length: " + dati.length);
        out.println();

        out.print(contenuto);
        out.flush();
    }
}
