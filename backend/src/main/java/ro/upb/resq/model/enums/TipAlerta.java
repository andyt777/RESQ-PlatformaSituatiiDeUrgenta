package ro.upb.resq.model.enums;

public enum TipAlerta {
    STOC_SUB_PRAG,
    PROGNOZA_EPUIZARE,
    /** Misiune blocată după prea multe coduri de confirmare greșite. */
    MISIUNE_BLOCATA,
    /** Un lot de stoc perisabil expiră în curând (FEFO — Etapa 3). */
    LOT_EXPIRA_CURAND
}
