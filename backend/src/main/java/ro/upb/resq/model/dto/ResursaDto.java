package ro.upb.resq.model.dto;

import ro.upb.resq.model.entity.Aliment;
import ro.upb.resq.model.entity.Apa;
import ro.upb.resq.model.entity.ArticolIgiena;
import ro.upb.resq.model.entity.Medicament;
import ro.upb.resq.model.entity.Resursa;

import java.io.Serializable;

/** Reprezentarea unei resurse din nomenclator (Java record + pattern matching pe sealed Resursa). */
public record ResursaDto(
        Long id,
        String nume,
        String tip,
        String unitateMasura,
        boolean perisabila
) implements Serializable {

    /** Pattern matching exhaustiv (Java 21) pe ierarhia sigilată Resursa. */
    public static ResursaDto din(Resursa resursa) {
        String codTip = switch (resursa) {
            case Apa ignored -> "APA";
            case Aliment ignored -> "ALIMENT";
            case Medicament ignored -> "MEDICAMENT";
            case ArticolIgiena ignored -> "ARTICOL_IGIENA";
        };
        return new ResursaDto(
                resursa.getId(),
                resursa.getNume(),
                codTip,
                resursa.getUnitateMasura(),
                resursa.estePerisabila()
        );
    }

    public Long getId() {
        return id;
    }

    public String getNume() {
        return nume;
    }

    public String getTip() {
        return tip;
    }

    public String getUnitateMasura() {
        return unitateMasura;
    }

    public boolean isPerisabila() {
        return perisabila;
    }
}
