package ro.upb.resq.model.dto;

import java.io.Serial;
import java.io.Serializable;

/** O întrebare captcha: id-ul se trimite înapoi împreună cu răspunsul. */
public class CaptchaDto implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private String id;
    private String intrebare;

    public CaptchaDto() {
    }

    public CaptchaDto(String id, String intrebare) {
        this.id = id;
        this.intrebare = intrebare;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getIntrebare() {
        return intrebare;
    }

    public void setIntrebare(String intrebare) {
        this.intrebare = intrebare;
    }
}
