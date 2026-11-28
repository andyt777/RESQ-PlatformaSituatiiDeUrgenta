package ro.upb.resq.model.dto;

import jakarta.validation.constraints.NotNull;

import java.io.Serial;
import java.io.Serializable;

/** Confirmarea alocării: adăpostul și voluntarul propuși sau alții, aleși de coordonator. */
public class AlocareRequest implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @NotNull(message = "adăpostul este obligatoriu")
    private Long adapostId;

    @NotNull(message = "voluntarul este obligatoriu")
    private Long voluntarId;

    public AlocareRequest() {
    }

    public AlocareRequest(Long adapostId, Long voluntarId) {
        this.adapostId = adapostId;
        this.voluntarId = voluntarId;
    }

    public Long getAdapostId() {
        return adapostId;
    }

    public void setAdapostId(Long adapostId) {
        this.adapostId = adapostId;
    }

    public Long getVoluntarId() {
        return voluntarId;
    }

    public void setVoluntarId(Long voluntarId) {
        this.voluntarId = voluntarId;
    }
}
