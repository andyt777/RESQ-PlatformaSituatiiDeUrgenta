package ro.upb.resq.model.dto;

import java.io.Serializable;
import java.time.LocalDateTime;

/** Corpul tuturor răspunsurilor de eroare: { "eroare", "mesaj", "timestamp" } (Java record, Serializable). */
public record EroareDto(String eroare, String mesaj, LocalDateTime timestamp) implements Serializable {

    public EroareDto(String eroare, String mesaj) {
        this(eroare, mesaj, LocalDateTime.now());
    }

    public String getEroare() {
        return eroare;
    }

    public String getMesaj() {
        return mesaj;
    }

    public LocalDateTime getTimestamp() {
        return timestamp;
    }
}
