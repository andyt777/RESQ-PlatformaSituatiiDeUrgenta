package ro.upb.resq.model.dto;

import ro.upb.resq.model.entity.CorecturaUrgenta;
import ro.upb.resq.model.enums.NivelUrgenta;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/** Corecție de urgență făcută de coordonator, folosită la reantrenarea modelului ML (SPEC 8.6). */
public class CorecturaUrgentaDto implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;
    private Long cerereId;
    private String descriere;
    private NivelUrgenta nivelSugerat;
    private NivelUrgenta nivelCorectat;
    private LocalDateTime data;
    private boolean folositaLaAntrenare;
    private String utilizatorNume;

    public CorecturaUrgentaDto() {
    }

    public static CorecturaUrgentaDto din(CorecturaUrgenta c) {
        CorecturaUrgentaDto dto = new CorecturaUrgentaDto();
        dto.id = c.getId();
        dto.cerereId = c.getCerere().getId();
        dto.descriere = c.getDescriere();
        dto.nivelSugerat = c.getNivelSugerat();
        dto.nivelCorectat = c.getNivelCorectat();
        dto.data = c.getData();
        dto.folositaLaAntrenare = c.isFolositaLaAntrenare();
        dto.utilizatorNume = c.getUtilizator().getNume();
        return dto;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getCerereId() {
        return cerereId;
    }

    public void setCerereId(Long cerereId) {
        this.cerereId = cerereId;
    }

    public String getDescriere() {
        return descriere;
    }

    public void setDescriere(String descriere) {
        this.descriere = descriere;
    }

    public NivelUrgenta getNivelSugerat() {
        return nivelSugerat;
    }

    public void setNivelSugerat(NivelUrgenta nivelSugerat) {
        this.nivelSugerat = nivelSugerat;
    }

    public NivelUrgenta getNivelCorectat() {
        return nivelCorectat;
    }

    public void setNivelCorectat(NivelUrgenta nivelCorectat) {
        this.nivelCorectat = nivelCorectat;
    }

    public LocalDateTime getData() {
        return data;
    }

    public void setData(LocalDateTime data) {
        this.data = data;
    }

    public boolean isFolositaLaAntrenare() {
        return folositaLaAntrenare;
    }

    public void setFolositaLaAntrenare(boolean folositaLaAntrenare) {
        this.folositaLaAntrenare = folositaLaAntrenare;
    }

    public String getUtilizatorNume() {
        return utilizatorNume;
    }

    public void setUtilizatorNume(String utilizatorNume) {
        this.utilizatorNume = utilizatorNume;
    }
}
