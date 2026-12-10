package it.esercizio;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.io.File;

public class GestoreConnessione {
    private static final String[][] TIPI = {
            {"txt", "text/plain"},
            {"md", "text/markdown"},
            {"csv", "text/csv"}
    };

    public static void gestisci(Socket socket) throws IOException {
        BufferedReader in = new BufferedReader(
                new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
        PrintWriter out = new PrintWriter(
                new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8));

        String richiesta = in.readLine();
        if (richiesta == null) return;

        System.out.println(richiesta);

        String accept = null;
        boolean intestazioneErrata = false;
        String riga;

        // Legge le intestazioni fino alla riga vuota.
        while ((riga = in.readLine()) != null && !riga.isEmpty()) {
            System.out.println(riga);

            int duePunti = riga.indexOf(':');
            if (duePunti == -1) {
                intestazioneErrata = true;
                continue;
            }

            String nome = riga.substring(0, duePunti).trim();
            String valore = riga.substring(duePunti + 1).trim();

            if (nome.equalsIgnoreCase("Accept")) {
                accept = valore;
            } else if (nome.equalsIgnoreCase("User-Agent")) {
                System.out.println("User-Agent: " + valore);
            }
            // Le altre intestazioni vengono ignorate.
        }

        // Se la connessione termina prima della riga vuota, non risponde.
        if (riga == null) return;

        if (intestazioneErrata) {
            rispondi(out, "400 Bad Request", "text/plain; charset=utf-8",
                    "Intestazione non valida.");
            return;
        }

        String[] parti = richiesta.trim().split("\\s+");

        if (parti.length != 3 || !parti[1].startsWith("/")) {
            rispondi(out, "400 Bad Request", "text/plain; charset=utf-8",
                    "Richiesta non valida.");
            return;
        }

        if (!parti[2].equals("HTTP/1.0") && !parti[2].equals("HTTP/1.1")) {
            rispondi(out, "505 HTTP Version Not Supported",
                    "text/plain; charset=utf-8", "Versione non supportata.");
            return;
        }

        if (!parti[0].equals("GET")) {
            rispondi(out, "501 Not Implemented", "text/plain; charset=utf-8",
                    "Comando non supportato.");
            return;
        }

        String nome = parti[1].substring(1);

        if (nome.isEmpty() || nome.contains(".") || nome.contains("/")
                || nome.contains("\\") || nome.contains(" ")) {
            rispondi(out, "400 Bad Request", "text/plain; charset=utf-8",
                    "Nome non valido.");
            return;
        }

        File cartella = new File("documenti");
        boolean ordinePredefinito = accept == null || accept.contains("*/*");

        File file = null;
        String tipoScelto = null;

        if (ordinePredefinito) {
            // Senza Accept o con */*: prova txt, md, csv.
            for (String[] tipo : TIPI) {
                File candidato = new File(cartella, nome + "." + tipo[0]);
                if (candidato.isFile()) {
                    file = candidato;
                    tipoScelto = tipo[1];
                    break;
                }
            }
        } else {
            // Prova i tipi MIME nell'ordine indicato da Accept.
            for (String richiesto : accept.split(",")) {
                richiesto = richiesto.trim();

                int puntoEVirgola = richiesto.indexOf(';');
                if (puntoEVirgola != -1) {
                    richiesto = richiesto.substring(0, puntoEVirgola).trim();
                }

                for (String[] tipo : TIPI) {
                    if (richiesto.equalsIgnoreCase(tipo[1])) {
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

            if (esiste && !ordinePredefinito) {
                rispondi(out, "406 Not Acceptable",
                        "text/plain; charset=utf-8", "Formato non accettato.");
            } else {
                rispondi(out, "404 Not Found",
                        "text/plain; charset=utf-8", "File non trovato.");
            }
            return;
        }

        try {
            String contenuto = Files.readString(file.toPath(), StandardCharsets.UTF_8);
            byte[] dati = contenuto.getBytes(StandardCharsets.UTF_8);

            riga(out, "HTTP/1.0 200 OK");
            riga(out, "Content-Type: " + tipoScelto + "; charset=utf-8");
            riga(out, "Content-Length: " + dati.length);
            riga(out, "Connection: close");
            riga(out, "");
            out.print(contenuto);
            out.flush();

            System.out.println("200");
        } catch (IOException e) {
            rispondi(out, "500 Internal Server Error",
                    "text/plain; charset=utf-8", "Errore di lettura.");
        }
    }

    // Invia una riga terminandola con CRLF.
    private static void riga(PrintWriter out, String testo) {
        out.print(testo + "\r\n");
    }

    private static void rispondi(
            PrintWriter out, String stato, String tipo, String testo) {

        byte[] dati = testo.getBytes(StandardCharsets.UTF_8);

        riga(out, "HTTP/1.0 " + stato);
        riga(out, "Content-Type: " + tipo);
        riga(out, "Content-Length: " + dati.length);
        riga(out, "Connection: close");
        riga(out, "");
        out.print(testo);
        out.flush();

        System.out.println(stato.split(" ")[0]);
    }
}
