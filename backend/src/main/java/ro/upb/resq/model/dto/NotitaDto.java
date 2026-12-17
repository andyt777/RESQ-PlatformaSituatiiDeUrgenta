package ro.upb.resq.model.dto;

import ro.upb.resq.model.entity.NotitaMisiune;
import ro.upb.resq.model.enums.Rol;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/** Notiță de comunicare pe cerere / misiune între coordonator și voluntar (Etapa 3). */
public record NotitaDto(
        Long id,
        Long cerereId,
        Long misiuneId,
        String autorNume,
        Rol autorRol,
        String mesaj,
        LocalDateTime creataLa
) implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    public static NotitaDto din(NotitaMisiune n) {
        return new NotitaDto(
                n.getId(),
                n.getCerere().getId(),
                n.getMisiune() == null ? null : n.getMisiune().getId(),
                n.getAutor().getNume(),
                n.getAutor().getRol(),
                n.getMesaj(),
                n.getCreataLa()
        );
    }
}
