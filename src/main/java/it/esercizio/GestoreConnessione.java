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

        // Il client può collegarsi e chiudere senza inviare una richiesta.
        if (richiesta == null) {
            return;
        }

        System.out.println("Richiesta ricevuta: " + richiesta);

        String pulita = richiesta.trim();

        if (pulita.isEmpty()) {
            inviaErrore(out, "ERR SYNTAX");
            return;
        }

        String[] parti = pulita.split("\\s+");

        if (!parti[0].equals("LEGGI")) {
            inviaErrore(out, "ERR UNKNOWNCMD");
            return;
        }

        if (parti.length != 2 || !nomeValido(parti[1])) {
            inviaErrore(out, "ERR SYNTAX");
            return;
        }

        File cartella = new File("documenti");
        File file = null;
        String tipoMime = null;

        // Cerca il file provando le estensioni nell'ordine indicato.
        for (String[] tipo : TIPI) {
            File candidato = new File(cartella, parti[1] + "." + tipo[0]);

            // Messaggio utile per controllare dove il server cerca il file.
            System.out.println("Cerco il file qui: " + candidato.getAbsolutePath());

            if (candidato.isFile()) {
                file = candidato;
                tipoMime = tipo[1];
                break;
            }
        }

        if (file == null) {
            inviaErrore(out, "ERR NOTFOUND");
            return;
        }

        byte[] dati;
        String contenuto;

        try {
            dati = Files.readAllBytes(file.toPath());
            contenuto = new String(dati, StandardCharsets.UTF_8);
        } catch (IOException e) {
            inviaErrore(out, "ERR READ");
            System.err.println("Impossibile leggere il file: " + e.getMessage());
            return;
        }

        out.println("OK FILE");
        out.println("Content-Type: " + tipoMime);
        out.println("Content-Length: " + dati.length);
        out.println(); // Separa le intestazioni dal contenuto.

        out.print(contenuto);
        out.flush(); // print() non svuota il buffer da solo.
    }

    private static boolean nomeValido(String nome) {
        return !nome.contains(".")
                && !nome.contains(" ")
                && !nome.contains("/")
                && !nome.contains("\\");
    }

    private static void inviaErrore(PrintWriter out, String stato) {
        out.println(stato);
        out.println(); // Anche gli errori hanno una riga vuota dopo lo stato.
    }
}
