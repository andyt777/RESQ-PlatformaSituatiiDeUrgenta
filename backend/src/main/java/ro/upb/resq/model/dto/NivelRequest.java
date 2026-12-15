package ro.upb.resq.model.dto;

import jakarta.validation.constraints.NotNull;
import ro.upb.resq.model.enums.NivelUrgenta;

import java.io.Serializable;

/** Cerere de schimbare a nivelului de urgență de către coordonator (Java record, Serializable). */
public record NivelRequest(
        @NotNull(message = "nivelul de urgență este obligatoriu")
        NivelUrgenta nivelUrgenta
) implements Serializable {

    public NivelUrgenta getNivelUrgenta() {
        return nivelUrgenta;
    }
}
