package ro.upb.resq.model.enums;

public enum StatusCerere {
    NOUA,
    ALOCATA,
    IN_LIVRARE,
    REZOLVATA,
    DUPLICAT;

    /** O cerere este activa cat timp nu a fost rezolvata sau unita cu alta. */
    public boolean esteActiva() {
        return this != REZOLVATA && this != DUPLICAT;
    }
}
