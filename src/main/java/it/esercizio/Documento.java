package it.esercizio;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class Documento {

    public enum Formato {
        TXT("txt", "text/plain"),
        MD("md", "text/markdown"),
        CSV("csv", "text/csv");

        private final String estensione;
        private final String mime;

        Formato(String estensione, String mime) {
            this.estensione = estensione;
            this.mime = mime;
        }

        public static Formato daMime(String mime) {
            if (mime == null) return null;
            String pulito = mime.split(";")[0].trim();
            for (Formato formato : values()) {
                if (formato.mime.equalsIgnoreCase(pulito)) {
                    return formato;
                }
            }
            return null;
        }
    }

    private static final DateTimeFormatter FORMATO_DATA = DateTimeFormatter.RFC_1123_DATE_TIME;

    private final File file;
    private final Formato formato;

    private Documento(File file, Formato formato) {
        this.file = file;
        this.formato = formato;
    }

    public static Documento cerca(File cartella, String risorsa, String accept) {
        for (Formato formato : formatiAccettati(accept)) {
            File file = new File(cartella, risorsa.substring(1) + "." + formato.estensione);
            if (file.isFile()) {
                return new Documento(file, formato);
            }
        }
        return null;
    }

    public static boolean esiste(File cartella, String risorsa) {
        return cerca(cartella, risorsa, "*/*") != null;
    }

    // Restituisce il File di destinazione per il comando PUT.
    public static File destinazione(File cartella, String risorsa, String contentType) {
        Formato formato = Formato.daMime(contentType);
        if (formato == null) {
            formato = Formato.TXT; // Formato predefinito se non specificato
        }
        return new File(cartella, risorsa.substring(1) + "." + formato.estensione);
    }

    private static List<Formato> formatiAccettati(String accept) {
        List<Formato> formati = new ArrayList<>();

        if (accept == null || accept.contains("*/*")) {
            formati.addAll(Arrays.asList(Formato.values()));
            return formati;
        }

        for (String richiesto : accept.split(",")) {
            Formato formato = Formato.daMime(richiesto);
            if (formato != null) {
                formati.add(formato);
            }
        }
        return formati;
    }

    public String leggi() throws IOException {
        return Files.readString(file.toPath(), StandardCharsets.UTF_8);
    }

    public String getMime() {
        return formato.mime;
    }

    // Restituisce la data di ultima modifica nel formato standard HTTP (GMT).
    public String getUltimaModifica() {
        return FORMATO_DATA.format(
                Instant.ofEpochMilli(file.lastModified()).atZone(ZoneOffset.UTC)
        );
    }

    // Confronta le date al secondo: true se il file non è stato modificato dopo la data richiesta.
    public boolean nonModificatoDopo(Instant dataRichiesta) {
        if (dataRichiesta == null) return false;
        return (file.lastModified() / 1000) <= dataRichiesta.getEpochSecond();
    }
}
