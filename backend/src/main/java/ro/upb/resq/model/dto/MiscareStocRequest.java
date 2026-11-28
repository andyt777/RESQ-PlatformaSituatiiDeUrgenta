package ro.upb.resq.model.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import ro.upb.resq.model.enums.TipMiscare;

import java.io.Serial;
import java.io.Serializable;

/** O donație (INTRARE) sau o distribuire (IESIRE). */
public class MiscareStocRequest implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @NotNull(message = "tipul mișcării este obligatoriu (INTRARE sau IESIRE)")
    private TipMiscare tip;

    @Min(value = 1, message = "cantitatea trebuie să fie cel puțin 1")
    @Max(value = 1_000_000, message = "cantitatea este prea mare")
    private int cantitate;

    public MiscareStocRequest() {
    }

    public MiscareStocRequest(TipMiscare tip, int cantitate) {
        this.tip = tip;
        this.cantitate = cantitate;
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
}
