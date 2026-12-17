package ro.upb.resq.model.dto;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/** Rezultatele căutării rapide (Ctrl+K) după cod, localitate/adresă, adăpost, voluntar sau incident. */
public record CautareRapidaDto(
        String interogare,
        List<RezultatCautare> rezultate
) implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    public record RezultatCautare(
            String tip,
            Long id,
            String titlu,
            String subtitlu,
            String ruta
    ) implements Serializable {

        @Serial
        private static final long serialVersionUID = 1L;
    }
}
