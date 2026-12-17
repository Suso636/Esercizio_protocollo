package it.esercizio;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class IndiceCartella {

    // Costruisce la pagina HTML con l'elenco di sottocartelle e file validi.
    public static String generaHtml(File cartella, String risorsa) {
        File[] elementi = cartella.listFiles();
        if (elementi != null) {
            Arrays.sort(elementi); // Ordina tutto in ordine alfabetico
        }

        List<File> sottocartelle = new ArrayList<>();
        List<File> fileValidi = new ArrayList<>();

        // 1. Separiamo le cartelle dai file con estensione supportata
        if (elementi != null) {
            for (File elemento : elementi) {
                if (elemento.isDirectory()) {
                    sottocartelle.add(elemento);
                } else if (elemento.isFile() && haEstensioneSupportata(elemento.getName())) {
                    fileValidi.add(elemento);
                }
            }
        }

        // Prefisso per i link: se siamo in "/" diventa "/", se siamo in "/avvisi" diventa "/avvisi/"
        String prefissoLink = risorsa.equals("/") ? "/" : risorsa + "/";

        StringBuilder html = new StringBuilder();
        html.append("<!DOCTYPE html>\n")
            .append("<html>\n")
            .append("<head><meta charset=\"utf-8\"><title>Archivio ").append(risorsa).append("</title></head>\n")
            .append("<body>\n")
            .append("  <h1>Archivio ").append(risorsa).append("</h1>\n")
            .append("  <ul>\n");

        // 2. Aggiungiamo prima tutte le sottocartelle
        for (File dir : sottocartelle) {
            String nome = dir.getName();
            html.append("    <li><a href=\"").append(prefissoLink).append(nome).append("\">")
                .append(nome).append("/</a></li>\n");
        }

        // 3. Aggiungiamo i file, raggruppando quelli che hanno lo stesso nome (es. avviso.txt e avviso.md)
        int i = 0;
        while (i < fileValidi.size()) {
            File corrente = fileValidi.get(i);
            String nomeSenzaEstensione = togliEstensione(corrente.getName());

            // Raccogliamo tutti i dettagli dei file con lo stesso nome (che sono uno accanto all'altro)
            StringBuilder dettagli = new StringBuilder();
            while (i < fileValidi.size() && togliEstensione(fileValidi.get(i).getName()).equals(nomeSenzaEstensione)) {
                File f = fileValidi.get(i);
                if (dettagli.length() > 0) {
                    dettagli.append(", ");
                }
                dettagli.append(prendiEstensione(f.getName()))
                        .append(" ")
                        .append(f.length())
                        .append(" byte");
                i++;
            }

            html.append("    <li><a href=\"").append(prefissoLink).append(nomeSenzaEstensione).append("\">")
                .append(nomeSenzaEstensione).append("</a> (").append(dettagli).append(")</li>\n");
        }

        html.append("  </ul>\n");

        // Link per tornare alla radice (solo se non siamo già in "/")
        if (!risorsa.equals("/")) {
            html.append("  <p><a href=\"/\">Torna all'inizio</a></p>\n");
        }

        html.append("</body>\n")
            .append("</html>\n");

        return html.toString();
    }

    // Controlla se il file finisce con .txt, .md, .csv o .html
    private static boolean haEstensioneSupportata(String nomeFile) {
        String ext = prendiEstensione(nomeFile);
        return !ext.isEmpty() && Documento.Formato.daEstensione(ext) != null;
    }

    // Da "gita.txt" restituisce "gita"
    private static String togliEstensione(String nomeFile) {
        int punto = nomeFile.lastIndexOf('.');
        return (punto == -1) ? nomeFile : nomeFile.substring(0, punto);
    }

    // Da "gita.txt" restituisce "txt"
    private static String prendiEstensione(String nomeFile) {
        int punto = nomeFile.lastIndexOf('.');
        return (punto == -1) ? "" : nomeFile.substring(punto + 1);
    }
}
