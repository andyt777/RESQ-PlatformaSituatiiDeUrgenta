package ro.upb.resq.model.dto;

import java.io.Serial;
import java.io.Serializable;

/**
 * Răspunsul la trimiterea unei cereri. Este SINGURUL loc în care codul de
 * confirmare apare în clar: în bază se păstrează doar hash-ul lui.
 */
public class CerereCreataDto implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    public static final String EXPLICATIE_URMARIRE =
            "Cu acest cod poți urmări oricând statusul cererii pe pagina de urmărire.";
    public static final String EXPLICATIE_CONFIRMARE =
            "Păstrează acest cod. Spune-l voluntarului DOAR când primești ajutorul. "
                    + "Nu se mai poate afișa ulterior.";

    private String codUrmarire;
    private String codConfirmare;
    private String explicatieUrmarire = EXPLICATIE_URMARIRE;
    private String explicatieConfirmare = EXPLICATIE_CONFIRMARE;
    private Integer timpEstimatMinute;

    public CerereCreataDto() {
    }

    public CerereCreataDto(String codUrmarire, String codConfirmare, Integer timpEstimatMinute) {
        this.codUrmarire = codUrmarire;
        this.codConfirmare = codConfirmare;
        this.timpEstimatMinute = timpEstimatMinute;
    }

    public String getCodUrmarire() {
        return codUrmarire;
    }

    public void setCodUrmarire(String codUrmarire) {
        this.codUrmarire = codUrmarire;
    }

    public String getCodConfirmare() {
        return codConfirmare;
    }

    public void setCodConfirmare(String codConfirmare) {
        this.codConfirmare = codConfirmare;
    }

    public String getExplicatieUrmarire() {
        return explicatieUrmarire;
    }

    public void setExplicatieUrmarire(String explicatieUrmarire) {
        this.explicatieUrmarire = explicatieUrmarire;
    }

    public String getExplicatieConfirmare() {
        return explicatieConfirmare;
    }

    public void setExplicatieConfirmare(String explicatieConfirmare) {
        this.explicatieConfirmare = explicatieConfirmare;
    }

    public Integer getTimpEstimatMinute() {
        return timpEstimatMinute;
    }

    public void setTimpEstimatMinute(Integer timpEstimatMinute) {
        this.timpEstimatMinute = timpEstimatMinute;
    }
}
