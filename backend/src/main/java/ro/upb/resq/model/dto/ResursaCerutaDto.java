package ro.upb.resq.model.dto;

import ro.upb.resq.model.entity.ResursaCeruta;

import java.io.Serial;
import java.io.Serializable;

public class ResursaCerutaDto implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long resursaId;
    private String nume;
    private int cantitate;
    private String unitateMasura;

    public ResursaCerutaDto() {
    }

    public static ResursaCerutaDto din(ResursaCeruta rc) {
        ResursaCerutaDto dto = new ResursaCerutaDto();
        dto.resursaId = rc.getResursa().getId();
        dto.nume = rc.getResursa().getNume();
        dto.cantitate = rc.getCantitate();
        dto.unitateMasura = rc.getResursa().getUnitateMasura();
        return dto;
    }

    public Long getResursaId() {
        return resursaId;
    }

    public void setResursaId(Long resursaId) {
        this.resursaId = resursaId;
    }

    public String getNume() {
        return nume;
    }

    public void setNume(String nume) {
        this.nume = nume;
    }

    public int getCantitate() {
        return cantitate;
    }

    public void setCantitate(int cantitate) {
        this.cantitate = cantitate;
    }

    public String getUnitateMasura() {
        return unitateMasura;
    }

    public void setUnitateMasura(String unitateMasura) {
        this.unitateMasura = unitateMasura;
    }
}
