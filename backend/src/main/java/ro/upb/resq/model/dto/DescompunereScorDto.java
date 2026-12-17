package ro.upb.resq.model.dto;

import java.io.Serial;
import java.io.Serializable;

/**
 * Descompunerea transparentă a scorului de prioritate („De ce e pe locul 1?”, IMPLEMENTARE.md — Etapa 3),
 * împreună cu explicația formulată de Grivei.
 */
public record DescompunereScorDto(
        double puncteUrgenta,
        double punctePersoane,
        double puncteVulnerabili,
        double puncteAsteptare,
        double ajustareStrategie,
        String strategie,
        String motivStrategie,
        double total,
        String explicatieGrivei
) implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;
}
