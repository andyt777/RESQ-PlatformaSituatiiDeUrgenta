package ro.upb.resq.model.dto;

import jakarta.validation.constraints.NotNull;

import java.io.Serializable;

/** Confirmarea alocării: adăpostul și voluntarul propuși sau alții, aleși de coordonator (Java record). */
public record AlocareRequest(
        @NotNull(message = "adăpostul este obligatoriu")
        Long adapostId,
        @NotNull(message = "voluntarul este obligatoriu")
        Long voluntarId
) implements Serializable {

    public Long getAdapostId() {
        return adapostId;
    }

    public Long getVoluntarId() {
        return voluntarId;
    }
}
