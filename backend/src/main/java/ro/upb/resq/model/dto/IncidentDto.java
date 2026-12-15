package ro.upb.resq.model.dto;

import ro.upb.resq.model.entity.Incident;
import ro.upb.resq.model.enums.StareIncident;
import ro.upb.resq.model.enums.TipIncident;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/** Incident major expus coordonatorului și administratorului. */
public record IncidentDto(
        Long id,
        TipIncident tip,
        String nume,
        String descriere,
        String judetCod,
        String judetNume,
        String poligonGeojson,
        LocalDateTime inceput,
        LocalDateTime sfarsit,
        StareIncident stare,
        String creatDeNume,
        long numarCereri
) implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    public static IncidentDto din(Incident incident, long numarCereri) {
        return new IncidentDto(
                incident.getId(),
                incident.getTip(),
                incident.getNume(),
                incident.getDescriere(),
                incident.getJudet().getCod(),
                incident.getJudet().getNume(),
                incident.getPoligonGeojson(),
                incident.getInceput(),
                incident.getSfarsit(),
                incident.getStare(),
                incident.getCreatDe() == null ? null : incident.getCreatDe().getNume(),
                numarCereri
        );
    }
}
