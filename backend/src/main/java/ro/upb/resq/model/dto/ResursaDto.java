package ro.upb.resq.model.dto;

import ro.upb.resq.model.entity.Resursa;

import java.io.Serial;
import java.io.Serializable;

public class ResursaDto implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;
    private String nume;
    private String tip;
    private String unitateMasura;
    private boolean perisabila;

    public ResursaDto() {
    }

    /** Polimorfic: tipul și perisabilitatea vin din subclasa concretă. */
    public static ResursaDto din(Resursa resursa) {
        ResursaDto dto = new ResursaDto();
        dto.id = resursa.getId();
        dto.nume = resursa.getNume();
        dto.tip = resursa.getTip();
        dto.unitateMasura = resursa.getUnitateMasura();
        dto.perisabila = resursa.estePerisabila();
        return dto;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getNume() {
        return nume;
    }

    public void setNume(String nume) {
        this.nume = nume;
    }

    public String getTip() {
        return tip;
    }

    public void setTip(String tip) {
        this.tip = tip;
    }

    public String getUnitateMasura() {
        return unitateMasura;
    }

    public void setUnitateMasura(String unitateMasura) {
        this.unitateMasura = unitateMasura;
    }

    public boolean isPerisabila() {
        return perisabila;
    }

    public void setPerisabila(boolean perisabila) {
        this.perisabila = perisabila;
    }
}
