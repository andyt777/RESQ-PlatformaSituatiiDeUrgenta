package ro.upb.resq.model.dto;

import ro.upb.resq.model.entity.Adapost;

import java.io.Serial;
import java.io.Serializable;

/** Gradul de ocupare al unui adăpost, inclus în raportul operațional (SPEC 6.9). */
public class OcupareAdapostDto implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;
    private String nume;
    /** Eticheta dată de entitate prin interfața Raportabil (setată de RaportService, folosită în CSV). */
    private String eticheta;
    private String judetCod;
    private int ocupare;
    private int capacitate;
    private double gradOcupare;

    public OcupareAdapostDto() {
    }

    public static OcupareAdapostDto din(Adapost adapost) {
        OcupareAdapostDto dto = new OcupareAdapostDto();
        dto.id = adapost.getId();
        dto.nume = adapost.getNume();
        dto.judetCod = adapost.getJudet().getCod();
        dto.ocupare = adapost.getOcupare();
        dto.capacitate = adapost.getCapacitate();
        dto.gradOcupare = Math.round(adapost.gradOcupare() * 10000.0) / 10000.0;
        return dto;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getNume() {
        return nume;
    }

    public void setNume(String nume) {
        this.nume = nume;
    }

    public String getEticheta() {
        return eticheta;
    }

    public void setEticheta(String eticheta) {
        this.eticheta = eticheta;
    }

    public String getJudetCod() {
        return judetCod;
    }

    public void setJudetCod(String judetCod) {
        this.judetCod = judetCod;
    }

    public int getOcupare() {
        return ocupare;
    }

    public void setOcupare(int ocupare) {
        this.ocupare = ocupare;
    }

    public int getCapacitate() {
        return capacitate;
    }

    public void setCapacitate(int capacitate) {
        this.capacitate = capacitate;
    }

    public double getGradOcupare() {
        return gradOcupare;
    }

    public void setGradOcupare(double gradOcupare) {
        this.gradOcupare = gradOcupare;
    }
}
