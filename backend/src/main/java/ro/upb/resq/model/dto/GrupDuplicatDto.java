package ro.upb.resq.model.dto;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

/** Grup de posibile duplicate, împreună cu indiciile („ce i-a dat de bănuit” — Etapa 4). */
public class GrupDuplicatDto implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;
    private LocalDateTime dataCreare;
    private List<CerereCoadaDto> cereri;
    private Integer distantaMaximaMetri;
    private Long diferentaMinute;
    private List<String> cuvinteComune;
    private String explicatie;

    public GrupDuplicatDto() {
    }

    public GrupDuplicatDto(Long id, LocalDateTime dataCreare, List<CerereCoadaDto> cereri) {
        this(id, dataCreare, cereri, null, null, List.of(), null);
    }

    public GrupDuplicatDto(Long id, LocalDateTime dataCreare, List<CerereCoadaDto> cereri,
                           Integer distantaMaximaMetri, Long diferentaMinute,
                           List<String> cuvinteComune, String explicatie) {
        this.id = id;
        this.dataCreare = dataCreare;
        this.cereri = cereri;
        this.distantaMaximaMetri = distantaMaximaMetri;
        this.diferentaMinute = diferentaMinute;
        this.cuvinteComune = cuvinteComune;
        this.explicatie = explicatie;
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

    public Integer getDistantaMaximaMetri() {
        return distantaMaximaMetri;
    }

    public void setDistantaMaximaMetri(Integer distantaMaximaMetri) {
        this.distantaMaximaMetri = distantaMaximaMetri;
    }

    public Long getDiferentaMinute() {
        return diferentaMinute;
    }

    public void setDiferentaMinute(Long diferentaMinute) {
        this.diferentaMinute = diferentaMinute;
    }

    public List<String> getCuvinteComune() {
        return cuvinteComune;
    }

    public void setCuvinteComune(List<String> cuvinteComune) {
        this.cuvinteComune = cuvinteComune;
    }

    public String getExplicatie() {
        return explicatie;
    }

    public void setExplicatie(String explicatie) {
        this.explicatie = explicatie;
    }
}
