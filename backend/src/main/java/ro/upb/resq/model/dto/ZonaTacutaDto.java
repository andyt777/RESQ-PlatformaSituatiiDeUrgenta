package ro.upb.resq.model.dto;

import java.io.Serial;
import java.io.Serializable;

/**
 * Localitate din aria unui incident din care nu a venit niciun semnal în ultimele X ore
 * („Zone tăcute”, IMPLEMENTARE.md — Etapa 2).
 */
public record ZonaTacutaDto(
        Long localitateId,
        String localitate,
        String judetCod,
        double latitudine,
        double longitudine,
        int populatie,
        int oreFaraSemnal,
        String mesajGrivei
) implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;
}
