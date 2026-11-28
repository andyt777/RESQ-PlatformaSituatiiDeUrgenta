package ro.upb.resq.config;

/**
 * Pragurile implicite de alerta pentru fiecare tip de resursa,
 * folosite cand o resursa se creeaza fara prag explicit.
 */
public final class PragImplicit {

    public static final int APA = 200;
    public static final int ALIMENT = 100;
    public static final int MEDICAMENT = 20;
    public static final int ARTICOL_IGIENA = 30;

    private PragImplicit() {
    }
}
