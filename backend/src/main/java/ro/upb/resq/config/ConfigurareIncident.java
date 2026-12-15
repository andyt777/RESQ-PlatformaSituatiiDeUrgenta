package ro.upb.resq.config;

import ro.upb.resq.model.enums.Abilitate;
import ro.upb.resq.model.enums.TipIncident;
import ro.upb.resq.model.enums.TipZonaHarta;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * Configurare declarativă per tip de incident (IMPLEMENTARE.md — Etapa 2),
 * încărcată și validată la pornire prin {@link ConfigurareIncidentFactory}.
 */
public record ConfigurareIncident(
        TipIncident tip,
        String denumire,
        String descriere,
        List<String> intrebariSuplimentare,
        List<String> tipuriCereri,
        List<String> resurseRecomandate,
        List<Abilitate> abilitatiRecomandate,
        List<TipZonaHarta> straturiHarta,
        int pragOreZonaTacuta
) implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;
}
