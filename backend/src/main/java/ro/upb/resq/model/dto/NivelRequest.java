package ro.upb.resq.model.dto;

import jakarta.validation.constraints.NotNull;
import ro.upb.resq.model.enums.NivelUrgenta;

import java.io.Serial;
import java.io.Serializable;

public class NivelRequest implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @NotNull(message = "nivelul de urgență este obligatoriu")
    private NivelUrgenta nivelUrgenta;

    public NivelRequest() {
    }

    public NivelRequest(NivelUrgenta nivelUrgenta) {
        this.nivelUrgenta = nivelUrgenta;
    }

    public NivelUrgenta getNivelUrgenta() {
        return nivelUrgenta;
    }

    public void setNivelUrgenta(NivelUrgenta nivelUrgenta) {
        this.nivelUrgenta = nivelUrgenta;
    }
}
