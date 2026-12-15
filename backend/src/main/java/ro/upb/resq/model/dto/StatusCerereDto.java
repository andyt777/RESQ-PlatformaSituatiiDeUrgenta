package ro.upb.resq.model.dto;

import ro.upb.resq.model.entity.CerereAjutor;
import ro.upb.resq.model.enums.NivelUrgenta;
import ro.upb.resq.model.enums.StatusCerere;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * Ce vede public oricine are codul de urmărire. Intenționat fără descriere,
 * adresă sau coordonate: codul poate ajunge la alte persoane.
 */
public class StatusCerereDto implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private String codUrmarire;
    private StatusCerere status;
    private NivelUrgenta nivelUrgenta;
    private LocalDateTime dataCreare;
    private LocalDateTime dataRezolvare;
    /** Estimarea ML (Etapa 5); null când serviciul ML lipsește. */
    private Integer timpEstimatMinute;
    /** true dacă cererea a trecut deja de etapa de evaluare (sugestie AI sau status dincolo de NOUA). */
    private boolean evaluata;

    public StatusCerereDto() {
    }

    public static StatusCerereDto din(CerereAjutor cerere) {
        StatusCerereDto dto = new StatusCerereDto();
        dto.codUrmarire = cerere.getCodUrmarire();
        dto.status = cerere.getStatus();
        dto.nivelUrgenta = cerere.getNivelUrgenta();
        dto.dataCreare = cerere.getDataCreare();
        dto.dataRezolvare = cerere.getDataRezolvare();
        dto.timpEstimatMinute = cerere.getTimpEstimatMinute();
        dto.evaluata = cerere.getNivelSugeratMl() != null || cerere.getStatus() != StatusCerere.NOUA;
        return dto;
    }

    public String getCodUrmarire() {
        return codUrmarire;
    }

    public void setCodUrmarire(String codUrmarire) {
        this.codUrmarire = codUrmarire;
    }

    public StatusCerere getStatus() {
        return status;
    }

    public void setStatus(StatusCerere status) {
        this.status = status;
    }

    public NivelUrgenta getNivelUrgenta() {
        return nivelUrgenta;
    }

    public void setNivelUrgenta(NivelUrgenta nivelUrgenta) {
        this.nivelUrgenta = nivelUrgenta;
    }

    public LocalDateTime getDataCreare() {
        return dataCreare;
    }

    public void setDataCreare(LocalDateTime dataCreare) {
        this.dataCreare = dataCreare;
    }

    public LocalDateTime getDataRezolvare() {
        return dataRezolvare;
    }

    public void setDataRezolvare(LocalDateTime dataRezolvare) {
        this.dataRezolvare = dataRezolvare;
    }

    public Integer getTimpEstimatMinute() {
        return timpEstimatMinute;
    }

    public void setTimpEstimatMinute(Integer timpEstimatMinute) {
        this.timpEstimatMinute = timpEstimatMinute;
    }

    public boolean isEvaluata() {
        return evaluata;
    }

    public void setEvaluata(boolean evaluata) {
        this.evaluata = evaluata;
    }
}
