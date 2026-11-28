package ro.upb.resq.model.dto;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

public class GrupDuplicatDto implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;
    private LocalDateTime dataCreare;
    private List<CerereCoadaDto> cereri;

    public GrupDuplicatDto() {
    }

    public GrupDuplicatDto(Long id, LocalDateTime dataCreare, List<CerereCoadaDto> cereri) {
        this.id = id;
        this.dataCreare = dataCreare;
        this.cereri = cereri;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public LocalDateTime getDataCreare() {
        return dataCreare;
    }

    public void setDataCreare(LocalDateTime dataCreare) {
        this.dataCreare = dataCreare;
    }

    public List<CerereCoadaDto> getCereri() {
        return cereri;
    }

    public void setCereri(List<CerereCoadaDto> cereri) {
        this.cereri = cereri;
    }
}
