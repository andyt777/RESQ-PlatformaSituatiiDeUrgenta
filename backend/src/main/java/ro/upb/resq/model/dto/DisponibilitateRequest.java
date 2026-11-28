package ro.upb.resq.model.dto;

import jakarta.validation.constraints.NotNull;

import java.io.Serial;
import java.io.Serializable;

public class DisponibilitateRequest implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @NotNull(message = "disponibilitatea este obligatorie")
    private Boolean disponibil;

    public DisponibilitateRequest() {
    }

    public DisponibilitateRequest(Boolean disponibil) {
        this.disponibil = disponibil;
    }

    public Boolean getDisponibil() {
        return disponibil;
    }

    public void setDisponibil(Boolean disponibil) {
        this.disponibil = disponibil;
    }
}
