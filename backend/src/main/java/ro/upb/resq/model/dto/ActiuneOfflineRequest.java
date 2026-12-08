package ro.upb.resq.model.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import ro.upb.resq.config.Validari;
import ro.upb.resq.model.enums.TipActiuneOffline;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/** O acțiune efectuată offline de voluntar (pornire sau finalizare misiune). */
public class ActiuneOfflineRequest implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @NotBlank(message = "Id-ul acțiunii este obligatoriu.")
    @Size(max = 64, message = "Id-ul acțiunii poate avea cel mult 64 de caractere.")
    private String id;

    @NotNull(message = "Tipul acțiunii este obligatoriu.")
    private TipActiuneOffline tip;

    @NotNull(message = "Id-ul misiunii este obligatoriu.")
    private Long misiuneId;

    @Size(max = 20, message = "Codul de confirmare este prea lung.")
    private String codConfirmare;

    private LocalDateTime moment;

    public ActiuneOfflineRequest() {
    }

    public ActiuneOfflineRequest(String id, TipActiuneOffline tip, Long misiuneId,
                                 String codConfirmare, LocalDateTime moment) {
        this.id = Validari.curata(id);
        this.tip = tip;
        this.misiuneId = misiuneId;
        this.codConfirmare = Validari.curata(codConfirmare);
        this.moment = moment;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = Validari.curata(id);
    }

    public TipActiuneOffline getTip() {
        return tip;
    }

    public void setTip(TipActiuneOffline tip) {
        this.tip = tip;
    }

    public Long getMisiuneId() {
        return misiuneId;
    }

    public void setMisiuneId(Long misiuneId) {
        this.misiuneId = misiuneId;
    }

    public String getCodConfirmare() {
        return codConfirmare;
    }

    public void setCodConfirmare(String codConfirmare) {
        this.codConfirmare = Validari.curata(codConfirmare);
    }

    public LocalDateTime getMoment() {
        return moment;
    }

    public void setMoment(LocalDateTime moment) {
        this.moment = moment;
    }
}
