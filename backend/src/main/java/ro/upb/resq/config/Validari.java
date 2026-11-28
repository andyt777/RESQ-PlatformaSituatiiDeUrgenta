package ro.upb.resq.config;

/** Expresiile regulate folosite la validare (SPEC 6.10). */
public final class Validari {

    /** Număr de mobil românesc: +407xxxxxxxx sau 07xxxxxxxx. */
    public static final String TELEFON_RO = "^(\\+40|0)7\\d{8}$";

    /** Email simplu: ceva@domeniu.tld, fără spații. */
    public static final String EMAIL = "^[\\w.+-]+@[\\w-]+(\\.[\\w-]+)*\\.[A-Za-z]{2,}$";

    /** Codul de urmărire al unei cereri, ex. RQ-7K3P9. */
    public static final String COD_URMARIRE = "^RQ-[2-9A-HJ-NP-Z]{5}$";

    private Validari() {
    }

    /**
     * Elimină spațiile de la capete înainte de validare, ca @Size să măsoare textul real
     * (altfel „          x” ar trece de minimul de 10 caractere).
     */
    public static String curata(String text) {
        return text == null ? null : text.strip();
    }

    /** BCrypt folosește cel mult 72 de OCTEȚI; o literă cu diacritice ocupă 2 octeți în UTF-8. */
    public static final int MAXIM_OCTETI_PAROLA = 72;

    public static boolean parolaIncapeInBcrypt(String parola) {
        return parola.getBytes(java.nio.charset.StandardCharsets.UTF_8).length <= MAXIM_OCTETI_PAROLA;
    }
}
