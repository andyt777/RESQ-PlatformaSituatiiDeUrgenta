package ro.upb.resq.model.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.io.Serial;
import java.io.Serializable;

/**
 * Confirmarea alocării: adăpostul principal, voluntarul, opțional al doilea adăpost (Plan B — Etapa 3),
 * opțional forțare peste pragul de efort cu motiv auditat și livrare fără contact (Etapa 5).
 */
public record AlocareRequest(
        @NotNull(message = "adăpostul este obligatoriu")
        Long adapostId,
        @NotNull(message = "voluntarul este obligatoriu")
        Long voluntarId,
        Long adapostSecundarId,
        Boolean forteazaPestePrag,
        @Size(max = 500)
        String motivFortare,
        Boolean livrareFaraContact
) implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    public AlocareRequest(Long adapostId, Long voluntarId) {
        this(adapostId, voluntarId, null, false, null, null);
    }

    public AlocareRequest(Long adapostId, Long voluntarId, Long adapostSecundarId) {
        this(adapostId, voluntarId, adapostSecundarId, false, null, null);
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

    public boolean isForteazaPestePrag() {
        return Boolean.TRUE.equals(forteazaPestePrag);
    }

    public String getMotivFortare() {
        return motivFortare;
    }

    public Boolean getLivrareFaraContact() {
        return livrareFaraContact;
    }
}
