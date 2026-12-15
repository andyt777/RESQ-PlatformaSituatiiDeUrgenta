package ro.upb.resq.model.dto;

import jakarta.validation.constraints.NotNull;

import java.io.Serializable;

/** Schimbarea disponibilității voluntarului logat (Java record, Serializable). */
public record DisponibilitateRequest(
        @NotNull(message = "disponibilitatea este obligatorie")
        Boolean disponibil
) implements Serializable {

    public Boolean getDisponibil() {
        return disponibil;
    }
}
