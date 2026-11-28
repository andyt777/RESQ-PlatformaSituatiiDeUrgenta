package ro.upb.resq.config;

/**
 * Ponderile scorului de prioritate (SPEC 6.4):
 * scor = 100·N + 5·min(P, 20) + 30·V + T/10.
 * O cerere SCAZUT trebuie să aștepte ~3.000 de minute ca să depășească o cerere CRITIC nouă
 * (diferența de 300 de puncte = 3.000 / 10). Ponderea mare a nivelului este intenționată.
 */
public final class PondereScor {

    /** Ponderea nivelului de urgență (N = 4 pentru CRITIC ... 1 pentru SCAZUT). */
    public static final int NIVEL = 100;
    /** Puncte pentru fiecare persoană afectată. */
    public static final int PERSOANE = 5;
    /** Peste acest număr de persoane, scorul nu mai crește. */
    public static final int MAXIM_PERSOANE = 20;
    /** Bonus dacă există vulnerabili sau răniți. */
    public static final int VULNERABILI = 30;
    /** Un punct la fiecare 10 minute de așteptare. */
    public static final int MINUTE_PE_PUNCT = 10;

    private PondereScor() {
    }
}
