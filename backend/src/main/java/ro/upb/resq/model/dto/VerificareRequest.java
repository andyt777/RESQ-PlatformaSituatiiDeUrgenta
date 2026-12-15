package ro.upb.resq.model.dto;

import jakarta.validation.constraints.NotNull;
import ro.upb.resq.model.enums.StareVerificare;

import java.io.Serial;
import java.io.Serializable;

/** Actualizarea stării de verificare a unei cereri de către coordonator (Etapa 2). */
public record VerificareRequest(
        @NotNull(message = "starea de verificare este obligatorie")
        StareVerificare stareVerificare
) implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;
}
