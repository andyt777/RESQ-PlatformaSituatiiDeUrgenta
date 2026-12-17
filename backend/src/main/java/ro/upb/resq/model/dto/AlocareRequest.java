package ro.upb.resq.model.dto;

import jakarta.validation.constraints.NotNull;

import java.io.Serial;
import java.io.Serializable;

/**
 * Confirmarea alocării: adăpostul principal, voluntarul și, opțional, un al doilea adăpost
 * pentru Plan B (împărțire pe cel mult două adăposturi — Etapa 3).
 */
public record AlocareRequest(
        @NotNull(message = "adăpostul este obligatoriu")
        Long adapostId,
        @NotNull(message = "voluntarul este obligatoriu")
        Long voluntarId,
        Long adapostSecundarId
) implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    public AlocareRequest(Long adapostId, Long voluntarId) {
        this(adapostId, voluntarId, null);
    }

    public Long getAdapostId() {
        return adapostId;
    }

    public Long getVoluntarId() {
        return voluntarId;
    }

    public Long getAdapostSecundarId() {
        return adapostSecundarId;
    }
}
