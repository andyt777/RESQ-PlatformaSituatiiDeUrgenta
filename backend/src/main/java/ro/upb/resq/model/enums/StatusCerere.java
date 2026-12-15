package ro.upb.resq.model.enums;

/**
 * Stările unei cereri de ajutor și automatul de tranziții permise (pattern State în enum, SPEC 6.6):
 * NOUA → ALOCATA → IN_LIVRARE → REZOLVATA, sau NOUA → DUPLICAT.
 */
public enum StatusCerere {
    NOUA,
    ALOCATA,
    IN_LIVRARE,
    REZOLVATA,
    DUPLICAT;

    /** O cerere este activă cât timp nu a fost rezolvată sau unită cu alta. */
    public boolean esteActiva() {
        return this != REZOLVATA && this != DUPLICAT;
    }

    /** Verifică dacă tranziția către noua stare este permisă conform ciclului de viață (SPEC 6.6). */
    public boolean poateTreceIn(StatusCerere destinatie) {
        if (destinatie == null) {
            return false;
        }
        return switch (this) {
            case NOUA -> destinatie == ALOCATA || destinatie == DUPLICAT;
            case ALOCATA -> destinatie == IN_LIVRARE;
            case IN_LIVRARE -> destinatie == REZOLVATA;
            case REZOLVATA, DUPLICAT -> false;
        };
    }
}
