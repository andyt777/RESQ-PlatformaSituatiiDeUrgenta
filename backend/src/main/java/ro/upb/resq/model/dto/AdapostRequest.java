package ro.upb.resq.model.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import static ro.upb.resq.config.Validari.curata;

import java.io.Serial;
import java.io.Serializable;

/** Datele trimise la adăugarea sau editarea unui adăpost. */
public class AdapostRequest implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @NotBlank(message = "numele este obligatoriu")
    @Size(max = 150, message = "numele are cel mult 150 de caractere")
    private String nume;

    @NotBlank(message = "adresa este obligatorie")
    @Size(max = 255, message = "adresa are cel mult 255 de caractere")
    private String adresa;

    @NotNull(message = "latitudinea este obligatorie")
    @DecimalMin(value = "-90", message = "latitudinea trebuie să fie între -90 și 90")
    @DecimalMax(value = "90", message = "latitudinea trebuie să fie între -90 și 90")
    private Double latitudine;

    @NotNull(message = "longitudinea este obligatorie")
    @DecimalMin(value = "-180", message = "longitudinea trebuie să fie între -180 și 180")
    @DecimalMax(value = "180", message = "longitudinea trebuie să fie între -180 și 180")
    private Double longitudine;

    @NotNull(message = "capacitatea este obligatorie")
    @Min(value = 1, message = "capacitatea trebuie să fie cel puțin 1")
    private Integer capacitate;

    @Min(value = 0, message = "ocuparea nu poate fi negativă")
    private int ocupare;

    @NotBlank(message = "codul județului este obligatoriu")
    private String judetCod;

    private boolean acceptaAnimale;

    public AdapostRequest() {
    }

    public boolean isAcceptaAnimale() { return acceptaAnimale; }
    public void setAcceptaAnimale(boolean acceptaAnimale) { this.acceptaAnimale = acceptaAnimale; }

    public AdapostRequest(String nume, String adresa, Double latitudine, Double longitudine,
                          Integer capacitate, int ocupare, String judetCod) {
        this.nume = curata(nume);
        this.adresa = curata(adresa);
        this.latitudine = latitudine;
        this.longitudine = longitudine;
        this.capacitate = capacitate;
        this.ocupare = ocupare;
        this.judetCod = curata(judetCod);
    }

    public String getNume() {
        return nume;
    }

    public void setNume(String nume) {
        this.nume = curata(nume);
    }

    public String getAdresa() {
        return adresa;
    }

    public void setAdresa(String adresa) {
        this.adresa = curata(adresa);
    }

    public Double getLatitudine() {
        return latitudine;
    }

    public void setLatitudine(Double latitudine) {
        this.latitudine = latitudine;
    }

    public Double getLongitudine() {
        return longitudine;
    }

    public void setLongitudine(Double longitudine) {
        this.longitudine = longitudine;
    }

    public Integer getCapacitate() {
        return capacitate;
    }

    public void setCapacitate(Integer capacitate) {
        this.capacitate = capacitate;
    }

    public int getOcupare() {
        return ocupare;
    }

    public void setOcupare(int ocupare) {
        this.ocupare = ocupare;
    }

    public String getJudetCod() {
        return judetCod;
    }

    public void setJudetCod(String judetCod) {
        this.judetCod = curata(judetCod);
    }
}
