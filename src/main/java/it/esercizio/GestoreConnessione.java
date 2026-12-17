package it.esercizio;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

public class GestoreConnessione {
    private static final File CARTELLA = new File("documenti");
    private static final String TESTO = "text/plain; charset=utf-8";

    private final Socket socket;

    public GestoreConnessione(Socket socket) {
        this.socket = socket;
    }

    public void gestisci() throws IOException {
        BufferedReader in = new BufferedReader(
                new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
        PrintWriter out = new PrintWriter(
                new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8));

        RichiestaHttp richiesta = RichiestaHttp.leggi(in);
        if (richiesta == null) return;

        RichiestaHttp.Errore errore = richiesta.getErrore();
        if (errore != null) {
            rispondi(out, errore.getStato(), TESTO, errore.getMessaggio());
            return;
        }

        Documento documento = richiesta.cercaDocumento(CARTELLA);

        if (documento == null) {
            if (!richiesta.accettaQualunque() && Documento.esiste(CARTELLA, richiesta.getRisorsa())) {
                rispondi(out, "406 Not Acceptable", TESTO, "Formato non accettato.");
            } else {
                rispondi(out, "404 Not Found", TESTO, "File non trovato.");
            }
            return;
        }

        try {
            rispondi(out, "200 OK", documento.getMime() + "; charset=utf-8", documento.leggi());
        } catch (IOException e) {
            rispondi(out, "500 Internal Server Error", TESTO, "Errore di lettura.");
        }
    }

    private void rispondi(PrintWriter out, String stato, String tipo, String corpo) {
        int lunghezza = corpo.getBytes(StandardCharsets.UTF_8).length;

        riga(out, "HTTP/1.0 " + stato);
        riga(out, "Content-Type: " + tipo);
        riga(out, "Content-Length: " + lunghezza);
        riga(out, "Connection: close");
        riga(out, "");
        out.print(corpo);
        out.flush();

        System.out.println(stato.split(" ")[0]);
    }

    // Invia una riga terminandola con CRLF.
    private void riga(PrintWriter out, String testo) {
        out.print(testo + "\r\n");
    }
}
