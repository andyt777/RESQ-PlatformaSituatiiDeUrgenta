package ro.upb.resq.model.enums;

/** Starea ciclului de viață al unui incident: ACTIV → INCHIS. */
public enum StareIncident {
    ACTIV,
    INCHIS;

    public boolean poateTreceIn(StareIncident destinatie) {
        return this == ACTIV && destinatie == INCHIS;
    }
}
