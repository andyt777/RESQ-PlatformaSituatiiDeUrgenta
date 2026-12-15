package ro.upb.resq.model.enums;

/**
 * Stările unei misiuni și automatul de tranziții permise (pattern State în enum, SPEC 6.6):
 * ACTIVA → IN_LIVRARE → FINALIZATA (sau → ANULATA din stările în curs).
 */
public enum StatusMisiune {
    ACTIVA,
    IN_LIVRARE,
    FINALIZATA,
    ANULATA;

    public boolean esteInCurs() {
        return this == ACTIVA || this == IN_LIVRARE;
    }

    /** Verifică dacă misiunea poate trece din starea curentă în starea destinație. */
    public boolean poateTreceIn(StatusMisiune destinatie) {
        if (destinatie == null) {
            return false;
        }
        return switch (this) {
            case ACTIVA -> destinatie == IN_LIVRARE || destinatie == ANULATA;
            case IN_LIVRARE -> destinatie == FINALIZATA || destinatie == ANULATA;
            case FINALIZATA, ANULATA -> false;
        };
    }
}
