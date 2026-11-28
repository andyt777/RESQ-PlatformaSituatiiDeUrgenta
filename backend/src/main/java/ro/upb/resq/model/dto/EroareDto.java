package ro.upb.resq.model.dto;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/** Corpul tuturor răspunsurilor de eroare: { "eroare", "mesaj", "timestamp" }. */
public class EroareDto implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private String eroare;
    private String mesaj;
    private LocalDateTime timestamp;

    public EroareDto() {
    }

    public EroareDto(String eroare, String mesaj) {
        this.eroare = eroare;
        this.mesaj = mesaj;
        this.timestamp = LocalDateTime.now();
    }

    public String getEroare() {
        return eroare;
    }

    public void setEroare(String eroare) {
        this.eroare = eroare;
    }

    public String getMesaj() {
        return mesaj;
    }

    public void setMesaj(String mesaj) {
        this.mesaj = mesaj;
    }

    public LocalDateTime getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(LocalDateTime timestamp) {
        this.timestamp = timestamp;
    }
}
