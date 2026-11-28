package ro.upb.resq.model.enums;

public enum StatusMisiune {
    ACTIVA,
    IN_LIVRARE,
    FINALIZATA,
    ANULATA;

    public boolean esteInCurs() {
        return this == ACTIVA || this == IN_LIVRARE;
    }
}
