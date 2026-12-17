package it.esercizio;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

public class RichiestaHttp {

    public enum Errore {
        INTESTAZIONE("400 Bad Request", "Intestazione non valida."),
        FORMATO("400 Bad Request", "Richiesta non valida."),
        VERSIONE("505 HTTP Version Not Supported", "Versione non supportata."),
        METODO("501 Not Implemented", "Comando non supportato."),
        RISORSA("400 Bad Request", "Nome non valido."),
        TIPO_NON_SUPPORTATO("415 Unsupported Media Type", "Formato non supportato.");

        private final String stato;
        private final String messaggio;

        Errore(String stato, String messaggio) {
            this.stato = stato;
            this.messaggio = messaggio;
        }

        public String getStato() {
            return stato;
        }

        public String getMessaggio() {
            return messaggio;
        }
    }

    private final String metodo;
    private final String risorsa;
    private final String versione;
    private final String accept;
    private final String contentType;
    private final Instant ifModifiedSince;
    private final byte[] corpo;
    private final boolean formatoValido;
    private final boolean intestazioneErrata;

    private RichiestaHttp(String primaRiga, String accept, String contentType,
                          Instant ifModifiedSince, byte[] corpo, boolean intestazioneErrata) {
        String[] parti = primaRiga.trim().split("\\s+");

        this.formatoValido = parti.length == 3 && parti[1].startsWith("/");
        this.metodo = parti[0];
        this.risorsa = formatoValido ? parti[1] : "";
        this.versione = parti.length == 3 ? parti[2] : "";
        this.accept = accept;
        this.contentType = contentType;
        this.ifModifiedSince = ifModifiedSince;
        this.corpo = corpo;
        this.intestazioneErrata = intestazioneErrata;
    }

    // Legge riga per riga dallo stream evitando di consumare i byte del body.
    private static String leggiRiga(InputStream in) throws IOException {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        int b;
        while ((b = in.read()) != -1) {
            if (b == '\n') break;
            if (b != '\r') buffer.write(b);
        }
        if (b == -1 && buffer.size() == 0) return null;
        return buffer.toString(StandardCharsets.UTF_8);
    }

    public static RichiestaHttp leggi(InputStream in) throws IOException {
        String primaRiga = leggiRiga(in);
        if (primaRiga == null) return null;

        System.out.println(primaRiga);

        String accept = null;
        String contentType = null;
        Instant ifModifiedSince = null;
        int contentLength = 0;
        boolean intestazioneErrata = false;
        String riga;

        while ((riga = leggiRiga(in)) != null && !riga.isEmpty()) {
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
            } else if (nome.equalsIgnoreCase("Content-Type")) {
                contentType = valore;
            } else if (nome.equalsIgnoreCase("Content-Length")) {
                try {
                    contentLength = Integer.parseInt(valore);
                } catch (NumberFormatException e) {
                    intestazioneErrata = true;
                }
            } else if (nome.equalsIgnoreCase("If-Modified-Since")) {
                try {
                    ifModifiedSince = ZonedDateTime.parse(valore, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant();
                } catch (DateTimeParseException e) {
                    // Se la data non è nel formato corretto, il server ignora l'intestazione.
                    ifModifiedSince = null;
                }
            }
        }

        if (riga == null) return null;

        byte[] corpo = new byte[0];
        if (contentLength > 0) {
            corpo = in.readNBytes(contentLength);
        }

        return new RichiestaHttp(primaRiga, accept, contentType, ifModifiedSince, corpo, intestazioneErrata);
    }

    public Errore getErrore() {
        if (intestazioneErrata) return Errore.INTESTAZIONE;
        if (!formatoValido) return Errore.FORMATO;
        if (!versione.equals("HTTP/1.0") && !versione.equals("HTTP/1.1")) return Errore.VERSIONE;
        if (!metodo.equals("GET") && !metodo.equals("HEAD") && !metodo.equals("PUT")) return Errore.METODO;
        if (!risorsaValida()) return Errore.RISORSA;
        if (metodo.equals("PUT") && contentType != null && Documento.Formato.daMime(contentType) == null) {
            return Errore.TIPO_NON_SUPPORTATO;
        }
        return null;
    }

    private boolean risorsaValida() {
        String[] segmenti = risorsa.split("/", -1);

        for (int i = 1; i < segmenti.length; i++) {
            String segmento = segmenti[i];
            if (segmento.isEmpty() || segmento.contains(".") || segmento.contains("\\")) {
                return false;
            }
        }
        return true;
    }

    public Documento cercaDocumento(File cartella) {
        return Documento.cerca(cartella, risorsa, accept);
    }

    public boolean accettaQualunque() {
        return accept == null || accept.contains("*/*");
    }

    public String getMetodo() {
        return metodo;
    }

    public boolean isHead() {
        return metodo.equals("HEAD");
    }

    public String getRisorsa() {
        return risorsa;
    }

    public String getContentType() {
        return contentType;
    }

    public Instant getIfModifiedSince() {
        return ifModifiedSince;
    }

    public byte[] getCorpo() {
        return corpo;
    }
}
