package ro.upb.resq.ml;

import java.io.Serial;
import java.io.Serializable;

/** Starea serviciului ML expusă în dashboard și în ecranul Modele ML (SPEC 8.8). */
public class MlHealthDto implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private boolean disponibil;
    private String status;
    private boolean modeleIncarcate;
    private int versiuneUrgenta;

    public MlHealthDto() {
    }

    public static MlHealthDto activ(boolean modeleIncarcate, int versiuneUrgenta) {
        return activ("ok", modeleIncarcate, versiuneUrgenta);
    }

    /** Serviciul răspunde; status „ok” sau „degraded” (un model nu s-a încărcat). */
    public static MlHealthDto activ(String status, boolean modeleIncarcate, int versiuneUrgenta) {
        MlHealthDto dto = new MlHealthDto();
        dto.disponibil = true;
        dto.status = status;
        dto.modeleIncarcate = modeleIncarcate;
        dto.versiuneUrgenta = versiuneUrgenta;
        return dto;
    }

    public static MlHealthDto indisponibil() {
        MlHealthDto dto = new MlHealthDto();
        dto.disponibil = false;
        dto.status = "indisponibil";
        dto.modeleIncarcate = false;
        dto.versiuneUrgenta = 0;
        return dto;
    }

    public boolean isDisponibil() {
        return disponibil;
    }

    public void setDisponibil(boolean disponibil) {
        this.disponibil = disponibil;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public boolean isModeleIncarcate() {
        return modeleIncarcate;
    }

    public void setModeleIncarcate(boolean modeleIncarcate) {
        this.modeleIncarcate = modeleIncarcate;
    }

    public int getVersiuneUrgenta() {
        return versiuneUrgenta;
    }

    public void setVersiuneUrgenta(int versiuneUrgenta) {
        this.versiuneUrgenta = versiuneUrgenta;
    }
}
