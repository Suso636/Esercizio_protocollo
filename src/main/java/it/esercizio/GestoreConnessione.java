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
    private static final String HTML = "text/html; charset=utf-8";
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

    private static void gestisciLettura(OutputStream out, RichiestaHttp richiesta) throws IOException {
        String risorsa = richiesta.getRisorsa();

        // 1. Controlliamo prima se la risorsa corrisponde a una cartella esistente
        File possibileCartella = risorsa.equals("/") ? CARTELLA : new File(CARTELLA, risorsa.substring(1));
        if (possibileCartella.isDirectory()) {
            gestisciCartella(out, possibileCartella, richiesta);
            return;
        }

        // 2. Altrimenti cerchiamo il documento normale
        Documento documento = richiesta.cercaDocumento(CARTELLA);

        if (documento == null) {
            if (!richiesta.accettaQualunque() && Documento.esiste(CARTELLA, risorsa)) {
                invia(out, "406 Not Acceptable", TESTO, bytes("Formato non accettato."), null, richiesta.isHead());
            } else {
                invia(out, "404 Not Found", TESTO, bytes("File non trovato."), null, richiesta.isHead());
            }
            return;
        }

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

    // Gestisce la visualizzazione di una cartella (index.html oppure elenco generato)
    private static void gestisciCartella(OutputStream out, File cartella, RichiestaHttp richiesta) throws IOException {
        // Facoltativo: se nella cartella esiste index.html, inviamo quello al posto dell'elenco
        File index = new File(cartella, "index.html");
        if (index.isFile()) {
            byte[] dati = Files.readAllBytes(index.toPath());
            invia(out, "200 OK", HTML, dati, null, richiesta.isHead());
            return;
        }

        // Altrimenti generiamo la pagina HTML con l'elenco dei file e delle sottocartelle
        String pagina = IndiceCartella.generaHtml(cartella, richiesta.getRisorsa());
        invia(out, "200 OK", HTML, bytes(pagina), null, richiesta.isHead());
    }

    private static void gestisciPut(OutputStream out, RichiestaHttp richiesta) throws IOException {
        if (richiesta.getRisorsa().equals("/")) {
            invia(out, "400 Bad Request", TESTO, bytes("Nome non valido."), null, false);
            return;
        }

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
