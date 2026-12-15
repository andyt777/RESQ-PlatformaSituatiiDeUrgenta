package ro.upb.resq.model.enums;

/**
 * Starea de verificare a unei cereri (IMPLEMENTARE.md — Etapa 2):
 * NEVERIFICATA → CONFIRMATA_TEREN (automat când voluntarul pornește misiunea) → CONFIRMATA_OFICIAL (coordonator).
 * Nu scade automat scorul de prioritate.
 */
public enum StareVerificare {
    NEVERIFICATA,
    CONFIRMATA_TEREN,
    CONFIRMATA_OFICIAL
}
