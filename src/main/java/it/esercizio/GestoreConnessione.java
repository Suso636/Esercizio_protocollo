package it.esercizio;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.Socket;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

public class GestoreConnessione {
    private static final Charset UTF8 = StandardCharsets.UTF_8;
    private static final String TESTO = "text/plain; charset=utf-8";
    private static final File CARTELLA = new File("documenti");

    public static void gestisci(Socket socket) throws IOException {
        InputStream in = socket.getInputStream();
        OutputStream out = socket.getOutputStream();

        RichiestaHttp richiesta = RichiestaHttp.leggi(in);
        if (richiesta == null) return;

        RichiestaHttp.Errore errore = richiesta.getErrore();
        if (errore != null) {
            invia(out, errore.getStato(), TESTO, bytes(errore.getMessaggio()), null, richiesta.isHead());
            return;
        }

        if (richiesta.getMetodo().equals("PUT")) {
            gestisciPut(out, richiesta);
        } else {
            gestisciLettura(out, richiesta);
        }
    }

    // GET e HEAD: verifica prima se il file esiste, poi se è stato modificato.
    private static void gestisciLettura(OutputStream out, RichiestaHttp richiesta) throws IOException {
        Documento documento = richiesta.cercaDocumento(CARTELLA);

        if (documento == null) {
            if (!richiesta.accettaQualunque() && Documento.esiste(CARTELLA, richiesta.getRisorsa())) {
                invia(out, "406 Not Acceptable", TESTO, bytes("Formato non accettato."), null, richiesta.isHead());
            } else {
                invia(out, "404 Not Found", TESTO, bytes("File non trovato."), null, richiesta.isHead());
            }
            return;
        }

        // Controllo If-Modified-Since: se non modificato, risponde 304 senza corpo.
        if (documento.nonModificatoDopo(richiesta.getIfModifiedSince())) {
            inviaNonModificato(out, documento.getUltimaModifica());
            return;
        }

        byte[] dati;
        try {
            dati = documento.leggi().getBytes(UTF8);
        } catch (IOException e) {
            invia(out, "500 Internal Server Error", TESTO, bytes("Errore di lettura."), null, richiesta.isHead());
            return;
        }

        invia(out, "200 OK", documento.getMime() + "; charset=utf-8", dati,
                documento.getUltimaModifica(), richiesta.isHead());
    }

    // PUT: crea o sostituisce il file con il body ricevuto.
    private static void gestisciPut(OutputStream out, RichiestaHttp richiesta) throws IOException {
        File file = Documento.destinazione(CARTELLA, richiesta.getRisorsa(), richiesta.getContentType());
        boolean nuovo = !file.exists();

        try {
            File cartellaFile = file.getParentFile();
            if (cartellaFile != null && !cartellaFile.exists()) {
                cartellaFile.mkdirs();
            }
            Files.write(file.toPath(), richiesta.getCorpo());
        } catch (IOException e) {
            invia(out, "500 Internal Server Error", TESTO, bytes("Errore di scrittura."), null, false);
            return;
        }

        if (nuovo) {
            invia(out, "201 Created", TESTO, bytes("Creato."), null, false);
        } else {
            invia(out, "200 OK", TESTO, bytes("Sostituito."), null, false);
        }
    }

    private static void invia(OutputStream out, String stato, String tipo,
                              byte[] corpo, String lastModified, boolean senzaCorpo) throws IOException {
        StringBuilder intestazioni = new StringBuilder();
        intestazioni.append("HTTP/1.0 ").append(stato).append("\r\n")
                    .append("Content-Type: ").append(tipo).append("\r\n")
                    .append("Content-Length: ").append(corpo.length).append("\r\n");

        if (lastModified != null) {
            intestazioni.append("Last-Modified: ").append(lastModified).append("\r\n");
        }

        intestazioni.append("Connection: close\r\n\r\n");

        out.write(intestazioni.toString().getBytes(UTF8));
        if (!senzaCorpo) {
            out.write(corpo);
        }
        out.flush();

        System.out.println(stato.split(" ")[0]);
    }

    // Risposta 304 Not Modified: nessun corpo e nessun Content-Type/Content-Length.
    private static void inviaNonModificato(OutputStream out, String lastModified) throws IOException {
        String intestazioni = "HTTP/1.0 304 Not Modified\r\n"
                + "Last-Modified: " + lastModified + "\r\n"
                + "Connection: close\r\n"
                + "\r\n";

        out.write(intestazioni.getBytes(UTF8));
        out.flush();

        System.out.println("304");
    }

    private static byte[] bytes(String testo) {
        return testo.getBytes(UTF8);
    }
}
