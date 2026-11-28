package ro.upb.resq.model.enums;

/**
 * Nivelul de urgenta al unei cereri. Ponderea intra direct in scorul de prioritate.
 */
public enum NivelUrgenta {
    CRITIC(4),
    RIDICAT(3),
    MEDIU(2),
    SCAZUT(1);

    private final int pondere;

    NivelUrgenta(int pondere) {
        this.pondere = pondere;
    }

    public int getPondere() {
        return pondere;
    }

    public boolean esteMaiUrgentDecat(NivelUrgenta altul) {
        return this.pondere > altul.pondere;
    }
}
