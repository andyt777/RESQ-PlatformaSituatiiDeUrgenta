package ro.upb.resq.model.dto;

import java.io.Serializable;

/** O întrebare captcha: id-ul se trimite înapoi împreună cu răspunsul (Java record, Serializable). */
public record CaptchaDto(String id, String intrebare) implements Serializable {

    public String getId() {
        return id;
    }

    public String getIntrebare() {
        return intrebare;
    }
}
