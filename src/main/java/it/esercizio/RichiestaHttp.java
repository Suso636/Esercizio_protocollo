package it.esercizio;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;

public class RichiestaHttp {

    // Ogni errore conosce il proprio stato HTTP e il messaggio da inviare.
    public enum Errore {
        INTESTAZIONE("400 Bad Request", "Intestazione non valida."),
        FORMATO("400 Bad Request", "Richiesta non valida."),
        VERSIONE("505 HTTP Version Not Supported", "Versione non supportata."),
        METODO("501 Not Implemented", "Comando non supportato."),
        RISORSA("400 Bad Request", "Nome non valido.");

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
    private final boolean formatoValido;
    private final boolean intestazioneErrata;

    private RichiestaHttp(String primaRiga, String accept, boolean intestazioneErrata) {
        String[] parti = primaRiga.trim().split("\\s+");

        this.formatoValido = parti.length == 3 && parti[1].startsWith("/");
        this.metodo = parti[0];
        this.risorsa = formatoValido ? parti[1] : "";
        this.versione = parti.length == 3 ? parti[2] : "";
        this.accept = accept;
        this.intestazioneErrata = intestazioneErrata;
    }

    // Legge la richiesta dal client. Restituisce null se la connessione si chiude prima.
    public static RichiestaHttp leggi(BufferedReader in) throws IOException {
        String primaRiga = in.readLine();
        if (primaRiga == null) return null;

        System.out.println(primaRiga);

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
        }

        // Se la connessione termina prima della riga vuota, non c'è risposta.
        if (riga == null) return null;

        return new RichiestaHttp(primaRiga, accept, intestazioneErrata);
    }

    // Restituisce il primo errore trovato, oppure null se la richiesta è valida.
    public Errore getErrore() {
        if (intestazioneErrata) return Errore.INTESTAZIONE;
        if (!formatoValido) return Errore.FORMATO;
        if (!versione.equals("HTTP/1.0") && !versione.equals("HTTP/1.1")) return Errore.VERSIONE;
        if (!metodo.equals("GET")) return Errore.METODO;
        if (!risorsaValida()) return Errore.RISORSA;
        return null;
    }

    // Una risorsa è valida se ogni segmento dopo il primo è non vuoto
    // e non contiene "." né "\". Il -1 conserva anche i segmenti vuoti finali.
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

    // Senza Accept oppure con */* il client accetta qualsiasi formato.
    public boolean accettaQualunque() {
        return accept == null || accept.contains("*/*");
    }

    public String getRisorsa() {
        return risorsa;
    }
}
