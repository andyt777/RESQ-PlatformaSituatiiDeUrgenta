package ro.upb.resq.model.dto;

import ro.upb.resq.model.entity.JurnalAudit;
import ro.upb.resq.model.enums.TipActiune;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

public class JurnalAuditDto implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;
    private TipActiune actiune;
    private String entitate;
    private Long entitateId;
    private String detalii;
    private LocalDateTime data;
    private Long utilizatorId;
    private String utilizatorNume;

    public JurnalAuditDto() {
    }

    public static JurnalAuditDto din(JurnalAudit intrare) {
        JurnalAuditDto dto = new JurnalAuditDto();
        dto.id = intrare.getId();
        dto.actiune = intrare.getActiune();
        dto.entitate = intrare.getEntitate();
        dto.entitateId = intrare.getEntitateId();
        dto.detalii = intrare.getDetalii();
        dto.data = intrare.getData();
        if (intrare.getUtilizator() != null) {
            dto.utilizatorId = intrare.getUtilizator().getId();
            dto.utilizatorNume = intrare.getUtilizator().getNume();
        }
        return dto;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public TipActiune getActiune() {
        return actiune;
    }

    public void setActiune(TipActiune actiune) {
        this.actiune = actiune;
    }

    public String getEntitate() {
        return entitate;
    }

    public void setEntitate(String entitate) {
        this.entitate = entitate;
    }

    public Long getEntitateId() {
        return entitateId;
    }

    public void setEntitateId(Long entitateId) {
        this.entitateId = entitateId;
    }

    public String getDetalii() {
        return detalii;
    }

    public void setDetalii(String detalii) {
        this.detalii = detalii;
    }

    public LocalDateTime getData() {
        return data;
    }

    public void setData(LocalDateTime data) {
        this.data = data;
    }

    public Long getUtilizatorId() {
        return utilizatorId;
    }

    public void setUtilizatorId(Long utilizatorId) {
        this.utilizatorId = utilizatorId;
    }

    public String getUtilizatorNume() {
        return utilizatorNume;
    }

    public void setUtilizatorNume(String utilizatorNume) {
        this.utilizatorNume = utilizatorNume;
    }
}
