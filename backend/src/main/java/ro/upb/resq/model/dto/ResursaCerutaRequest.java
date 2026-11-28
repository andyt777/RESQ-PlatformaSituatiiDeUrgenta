package ro.upb.resq.model.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.io.Serial;
import java.io.Serializable;

public class ResursaCerutaRequest implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @NotNull(message = "resursa este obligatorie")
    private Long resursaId;

    @Min(value = 1, message = "cantitatea cerută trebuie să fie cel puțin 1")
    @Max(value = 10_000, message = "cantitatea cerută este prea mare")
    private int cantitate;

    public ResursaCerutaRequest() {
    }

    public ResursaCerutaRequest(Long resursaId, int cantitate) {
        this.resursaId = resursaId;
        this.cantitate = cantitate;
    }

    public Long getResursaId() {
        return resursaId;
    }

    public void setResursaId(Long resursaId) {
        this.resursaId = resursaId;
    }

    public int getCantitate() {
        return cantitate;
    }

    public void setCantitate(int cantitate) {
        this.cantitate = cantitate;
    }
}
