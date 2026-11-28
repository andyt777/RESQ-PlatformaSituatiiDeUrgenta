package ro.upb.resq.model.dto;

import ro.upb.resq.model.entity.Alerta;
import ro.upb.resq.model.entity.Stoc;
import ro.upb.resq.model.enums.TipAlerta;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

public class AlertaDto implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;
    private TipAlerta tip;
    private String mesaj;
    private LocalDateTime data;
    private boolean citita;
    private Double zileRamase;
    private Long stocId;
    private Long adapostId;
    private String adapostNume;
    private String resursaNume;
    private Long misiuneId;

    public AlertaDto() {
    }

    public static AlertaDto din(Alerta alerta) {
        AlertaDto dto = new AlertaDto();
        dto.id = alerta.getId();
        dto.tip = alerta.getTip();
        dto.mesaj = alerta.getMesaj();
        dto.data = alerta.getData();
        dto.citita = alerta.isCitita();
        dto.zileRamase = alerta.getZileRamase();
        Stoc stoc = alerta.getStoc();
        if (stoc != null) {
            dto.stocId = stoc.getId();
            dto.adapostId = stoc.getAdapost().getId();
            dto.adapostNume = stoc.getAdapost().getNume();
            dto.resursaNume = stoc.getResursa().getNume();
        }
        if (alerta.getMisiune() != null) {
            dto.misiuneId = alerta.getMisiune().getId();
        }
        return dto;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public TipAlerta getTip() {
        return tip;
    }

    public void setTip(TipAlerta tip) {
        this.tip = tip;
    }

    public String getMesaj() {
        return mesaj;
    }

    public void setMesaj(String mesaj) {
        this.mesaj = mesaj;
    }

    public LocalDateTime getData() {
        return data;
    }

    public void setData(LocalDateTime data) {
        this.data = data;
    }

    public boolean isCitita() {
        return citita;
    }

    public void setCitita(boolean citita) {
        this.citita = citita;
    }

    public Double getZileRamase() {
        return zileRamase;
    }

    public void setZileRamase(Double zileRamase) {
        this.zileRamase = zileRamase;
    }

    public Long getStocId() {
        return stocId;
    }

    public void setStocId(Long stocId) {
        this.stocId = stocId;
    }

    public Long getAdapostId() {
        return adapostId;
    }

    public void setAdapostId(Long adapostId) {
        this.adapostId = adapostId;
    }

    public String getAdapostNume() {
        return adapostNume;
    }

    public void setAdapostNume(String adapostNume) {
        this.adapostNume = adapostNume;
    }

    public String getResursaNume() {
        return resursaNume;
    }

    public void setResursaNume(String resursaNume) {
        this.resursaNume = resursaNume;
    }

    public Long getMisiuneId() {
        return misiuneId;
    }

    public void setMisiuneId(Long misiuneId) {
        this.misiuneId = misiuneId;
    }
}
