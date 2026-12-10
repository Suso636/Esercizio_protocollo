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
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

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

        System.out.println(richiesta);

        Map<String, String> intestazioni = new HashMap<>();
        boolean intestazioneNonValida = false;
        boolean rigaVuotaRicevuta = false;

        // Legge le intestazioni fino alla riga vuota.
        while (true) {
            String riga = in.readLine();

            // La richiesta è incompleta: non inviare risposta.
            if (riga == null) {
                return;
            }

            System.out.println(riga);

            if (riga.isEmpty()) {
                rigaVuotaRicevuta = true;
                break;
            }

            int separatore = riga.indexOf(':');

            if (separatore < 0) {
                intestazioneNonValida = true;
                continue;
            }

            String nome = riga.substring(0, separatore)
                    .trim()
                    .toLowerCase(Locale.ROOT);
            String valore = riga.substring(separatore + 1).trim();

            intestazioni.put(nome, valore);
        }

        if (!rigaVuotaRicevuta) {
            return;
        }

        if (intestazioneNonValida) {
            inviaRisposta(out, "400 Bad Request", "text/plain; charset=utf-8",
                    "Intestazione non valida.");
            return;
        }

        String userAgent = intestazioni.get("user-agent");
        if (userAgent != null) {
            System.out.println("User-Agent: " + userAgent);
        }

        String[] parti = richiesta.trim().isEmpty()
                ? new String[0]
                : richiesta.trim().split("\\s+");

        if (parti.length != 3) {
            inviaRisposta(out, "400 Bad Request", "text/plain; charset=utf-8",
                    "Richiesta non valida.");
            return;
        }

        if (!parti[1].startsWith("/")) {
            inviaRisposta(out, "400 Bad Request", "text/plain; charset=utf-8",
                    "Risorsa non valida.");
            return;
        }

        if (!parti[2].startsWith("ARCH/")) {
            inviaRisposta(out, "400 Bad Request", "text/plain; charset=utf-8",
                    "Versione del protocollo non valida.");
            return;
        }

        if (!parti[2].equals(VERSIONE)) {
            inviaRisposta(out, "505 Version Not Supported", "text/plain; charset=utf-8",
                    "Versione del protocollo non supportata.");
            return;
        }

        if (!parti[0].equals("LEGGI")) {
            inviaRisposta(out, "501 Not Implemented", "text/plain; charset=utf-8",
                    "Comando non supportato.");
            return;
        }

        String nome = parti[1].substring(1);

        if (!nomeValido(nome)) {
            inviaRisposta(out, "400 Bad Request", "text/plain; charset=utf-8",
                    "Richiesta non valida.");
            return;
        }

        File cartella = new File("documenti");
        String accept = intestazioni.get("accept");

        File file = null;
        String tipoMime = null;

        // Senza Accept, oppure con */*, mantiene l'ordine predefinito.
        if (accept == null || contieneWildcard(accept)) {
            for (String[] tipo : TIPI) {
                File candidato = new File(cartella, nome + "." + tipo[0]);

                System.out.println("Cerco il file qui: "
                        + candidato.getAbsolutePath());

                if (candidato.isFile()) {
                    file = candidato;
                    tipoMime = tipo[1];
                    break;
                }
            }
        } else {
            // Prova i tipi richiesti nell'ordine indicato in Accept.
            String[] tipiAccettati = accept.split(",");

            for (String tipoAccettato : tipiAccettati) {
                String mime = tipoAccettato.split(";", 2)[0]
                        .trim()
                        .toLowerCase(Locale.ROOT);

                for (String[] tipo : TIPI) {
                    String mimeSupportato = tipo[1].split(";", 2)[0]
                            .trim()
                            .toLowerCase(Locale.ROOT);

                    if (mime.equals(mimeSupportato)) {
                        File candidato = new File(cartella, nome + "." + tipo[0]);

                        System.out.println("Cerco il file qui: "
                                + candidato.getAbsolutePath());

                        if (candidato.isFile()) {
                            file = candidato;
                            tipoMime = tipo[1];
                            break;
                        }
                    }
                }

                if (file != null) {
                    break;
                }
            }

            // Se non è stato trovato un tipo accettato, controlla se esiste
            // comunque una versione del file con un'altra estensione.
            if (file == null && esisteQualcheVersione(cartella, nome)) {
                inviaRisposta(out, "406 Not Acceptable",
                        "text/plain; charset=utf-8",
                        "Nessun formato disponibile è accettato.");
                return;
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

    private static boolean contieneWildcard(String accept) {
        for (String tipo : accept.split(",")) {
            String mime = tipo.split(";", 2)[0]
                    .trim()
                    .toLowerCase(Locale.ROOT);

            if (mime.equals("*/*")) {
                return true;
            }
        }

        return false;
    }

    private static boolean esisteQualcheVersione(File cartella, String nome) {
        for (String[] tipo : TIPI) {
            File candidato = new File(cartella, nome + "." + tipo[0]);

            System.out.println("Cerco il file qui: "
                    + candidato.getAbsolutePath());

            if (candidato.isFile()) {
                return true;
            }
        }

        return false;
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

        // Registra il codice di stato dopo le righe della richiesta.
        System.out.println(stato.split("\\s+", 2)[0]);
    }
}
