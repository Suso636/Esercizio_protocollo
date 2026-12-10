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

    // Estensioni nell'ordine predefinito e relativo tipo MIME.
    private static final String[][] TIPI = {
            {"txt", "text/plain"},
            {"md", "text/markdown"},
            {"csv", "text/csv"}
    };

    public static void gestisci(Socket socket) throws IOException {
        BufferedReader in = new BufferedReader(
                new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
        PrintWriter out = new PrintWriter(
                new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8),
                true);

        String richiesta = in.readLine();
        if (richiesta == null) return;

        System.out.println(richiesta);

        Map<String, String> intestazioni = new HashMap<>();
        boolean intestazioneErrata = false;
        String riga;

        // Legge le intestazioni fino alla riga vuota.
        while ((riga = in.readLine()) != null) {
            System.out.println(riga);
            if (riga.isEmpty()) break;

            int duePunti = riga.indexOf(':');
            if (duePunti < 0) {
                intestazioneErrata = true;
            } else {
                String nome = riga.substring(0, duePunti).trim()
                        .toLowerCase(Locale.ROOT);
                String valore = riga.substring(duePunti + 1).trim();
                intestazioni.put(nome, valore);
            }
        }

        // Connessione chiusa prima della riga vuota: non risponde.
        if (riga == null) return;

        String userAgent = intestazioni.get("user-agent");
        if (userAgent != null) System.out.println("User-Agent: " + userAgent);

        if (intestazioneErrata) {
            rispondi(out, "400 Bad Request", "Intestazione non valida.");
            return;
        }

        String[] parti = richiesta.trim().split("\\s+");
        if (parti.length != 3
                || !parti[1].startsWith("/")
                || !parti[2].startsWith("ARCH/")) {
            rispondi(out, "400 Bad Request", "Richiesta non valida.");
            return;
        }

        if (!parti[2].equals(VERSIONE)) {
            rispondi(out, "505 Version Not Supported",
                    "Versione non supportata.");
            return;
        }

        if (!parti[0].equals("LEGGI")) {
            rispondi(out, "501 Not Implemented", "Comando non supportato.");
            return;
        }

        String nome = parti[1].substring(1);
        if (nome.isEmpty() || nome.contains(".") || nome.contains("/")
                || nome.contains("\\") || nome.contains(" ")) {
            rispondi(out, "400 Bad Request", "Nome non valido.");
            return;
        }

        File cartella = new File("documenti");
        String accept = intestazioni.get("accept");
        boolean usaOrdinePredefinito = accept == null
                || accept.toLowerCase(Locale.ROOT).contains("*/*");

        File file = null;
        String tipoScelto = null;

        // Se Accept manca o include */*, usa l'ordine txt, md, csv.
        if (usaOrdinePredefinito) {
            for (String[] tipo : TIPI) {
                File candidato = new File(cartella, nome + "." + tipo[0]);
                if (candidato.isFile()) {
                    file = candidato;
                    tipoScelto = tipo[1];
                    break;
                }
            }
        } else {
            // Altrimenti prova i tipi MIME nell'ordine richiesto.
            for (String richiesto : accept.split(",")) {
                String mime = richiesto.split(";", 2)[0]
                        .trim().toLowerCase(Locale.ROOT);

                for (String[] tipo : TIPI) {
                    if (mime.equals(tipo[1])) {
                        File candidato = new File(cartella, nome + "." + tipo[0]);
                        if (candidato.isFile()) {
                            file = candidato;
                            tipoScelto = tipo[1];
                            break;
                        }
                    }
                }
                if (file != null) break;
            }
        }

        if (file == null) {
            boolean esiste = false;
            for (String[] tipo : TIPI) {
                if (new File(cartella, nome + "." + tipo[0]).isFile()) {
                    esiste = true;
                    break;
                }
            }

            if (esiste && !usaOrdinePredefinito) {
                rispondi(out, "406 Not Acceptable", "Formato non accettato.");
            } else {
                rispondi(out, "404 Not Found", "File non trovato.");
            }
            return;
        }

        try {
            String contenuto = Files.readString(file.toPath(), StandardCharsets.UTF_8);
            byte[] dati = contenuto.getBytes(StandardCharsets.UTF_8);

            out.println(VERSIONE + " 200 OK");
            out.println("Content-Type: " + tipoScelto + "; charset=utf-8");
            out.println("Content-Length: " + dati.length);
            out.println();
            out.print(contenuto);
            out.flush();
            System.out.println("200");
        } catch (IOException e) {
            rispondi(out, "500 Internal Server Error", "Errore di lettura.");
        }
    }

    private static void rispondi(PrintWriter out, String stato, String testo) {
        byte[] dati = testo.getBytes(StandardCharsets.UTF_8);

        out.println(VERSIONE + " " + stato);
        out.println("Content-Type: text/plain; charset=utf-8");
        out.println("Content-Length: " + dati.length);
        out.println();
        out.print(testo);
        out.flush();

        System.out.println(stato.split(" ")[0]);
    }
}
