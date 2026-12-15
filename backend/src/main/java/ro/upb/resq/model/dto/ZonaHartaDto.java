package ro.upb.resq.model.dto;

import ro.upb.resq.model.entity.ZonaHarta;
import ro.upb.resq.model.enums.TipZonaHarta;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/** Zonă geografică (poligon/polilinie) atașată unui incident pe harta dispeceratului. */
public record ZonaHartaDto(
        Long id,
        TipZonaHarta tip,
        String nume,
        String descriere,
        String geometrieGeojson,
        Long incidentId,
        LocalDateTime creataLa
) implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    public static ZonaHartaDto din(ZonaHarta zona) {
        return new ZonaHartaDto(
                zona.getId(),
                zona.getTip(),
                zona.getNume(),
                zona.getDescriere(),
                zona.getGeometrieGeojson(),
                zona.getIncident().getId(),
                zona.getCreataLa()
        );
    }
}
