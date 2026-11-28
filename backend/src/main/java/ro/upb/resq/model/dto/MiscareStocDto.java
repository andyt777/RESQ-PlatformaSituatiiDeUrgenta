package ro.upb.resq.model.dto;

import ro.upb.resq.model.entity.MiscareStoc;
import ro.upb.resq.model.enums.TipMiscare;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

public class MiscareStocDto implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;
    private Long stocId;
    private TipMiscare tip;
    private int cantitate;
    private LocalDateTime data;
    private String responsabil;

    public MiscareStocDto() {
    }

    public static MiscareStocDto din(MiscareStoc miscare) {
        MiscareStocDto dto = new MiscareStocDto();
        dto.id = miscare.getId();
        dto.stocId = miscare.getStoc().getId();
        dto.tip = miscare.getTip();
        dto.cantitate = miscare.getCantitate();
        dto.data = miscare.getData();
        dto.responsabil = miscare.getResponsabil().getNume();
        return dto;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getStocId() {
        return stocId;
    }

    public void setStocId(Long stocId) {
        this.stocId = stocId;
    }

    public TipMiscare getTip() {
        return tip;
    }

    public void setTip(TipMiscare tip) {
        this.tip = tip;
    }

    public int getCantitate() {
        return cantitate;
    }

    public void setCantitate(int cantitate) {
        this.cantitate = cantitate;
    }

    public LocalDateTime getData() {
        return data;
    }

    public void setData(LocalDateTime data) {
        this.data = data;
    }

    public String getResponsabil() {
        return responsabil;
    }

    public void setResponsabil(String responsabil) {
        this.responsabil = responsabil;
    }
}
