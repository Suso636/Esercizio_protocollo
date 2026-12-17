package it.esercizio;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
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

        // Restituisce il formato corrispondente al MIME, oppure null.
        public static Formato daMime(String mime) {
            for (Formato formato : values()) {
                if (formato.mime.equalsIgnoreCase(mime)) {
                    return formato;
                }
            }
            return null;
        }
    }

    private final File file;
    private final Formato formato;

    private Documento(File file, Formato formato) {
        this.file = file;
        this.formato = formato;
    }

    // Cerca il file nei formati indicati da Accept, nell'ordine in cui compaiono.
    public static Documento cerca(File cartella, String risorsa, String accept) {
        for (Formato formato : formatiAccettati(accept)) {
            // /avvisi/gita → avvisi/gita.txt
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

    private static List<Formato> formatiAccettati(String accept) {
        List<Formato> formati = new ArrayList<>();

        if (accept == null || accept.contains("*/*")) {
            formati.addAll(Arrays.asList(Formato.values()));
            return formati;
        }

        for (String richiesto : accept.split(",")) {
            // Elimina eventuali parametri, per esempio "; q=0.9".
            Formato formato = Formato.daMime(richiesto.split(";")[0].trim());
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
}
