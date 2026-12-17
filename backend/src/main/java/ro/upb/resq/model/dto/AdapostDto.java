package ro.upb.resq.model.dto;

import ro.upb.resq.model.entity.Adapost;
import ro.upb.resq.model.enums.StareCladire;

import java.io.Serial;
import java.io.Serializable;

public class AdapostDto implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;
    private String nume;
    private String adresa;
    private double latitudine;
    private double longitudine;
    private int capacitate;
    private int ocupare;
    private double gradOcupare;
    private String judetCod;
    private String judetNume;
    private boolean acceptaAnimale;
    private String codQrCheckin;
    private StareCladire stareCladire;

    public AdapostDto() {
    }

    /** Se apelează în interiorul tranzacției, pentru că județul se încarcă leneș. */
    public static AdapostDto din(Adapost adapost) {
        AdapostDto dto = new AdapostDto();
        dto.id = adapost.getId();
        dto.nume = adapost.getNume();
        dto.adresa = adapost.getAdresa();
        dto.latitudine = adapost.getLatitudine();
        dto.longitudine = adapost.getLongitudine();
        dto.capacitate = adapost.getCapacitate();
        dto.ocupare = adapost.getOcupare();
        dto.gradOcupare = adapost.gradOcupare();
        dto.judetCod = adapost.getJudet().getCod();
        dto.judetNume = adapost.getJudet().getNume();
        dto.acceptaAnimale = adapost.isAcceptaAnimale();
        dto.codQrCheckin = adapost.getCodQrCheckin();
        dto.stareCladire = adapost.getStareCladire();
        return dto;
    }

    public boolean isAcceptaAnimale() { return acceptaAnimale; }
    public void setAcceptaAnimale(boolean acceptaAnimale) { this.acceptaAnimale = acceptaAnimale; }
    public String getCodQrCheckin() { return codQrCheckin; }
    public void setCodQrCheckin(String codQrCheckin) { this.codQrCheckin = codQrCheckin; }
    public StareCladire getStareCladire() { return stareCladire; }
    public void setStareCladire(StareCladire stareCladire) { this.stareCladire = stareCladire; }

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

    public String getAdresa() {
        return adresa;
    }

    public void setAdresa(String adresa) {
        this.adresa = adresa;
    }

    public double getLatitudine() {
        return latitudine;
    }

    public void setLatitudine(double latitudine) {
        this.latitudine = latitudine;
    }

    public double getLongitudine() {
        return longitudine;
    }

    public void setLongitudine(double longitudine) {
        this.longitudine = longitudine;
    }

    public int getCapacitate() {
        return capacitate;
    }

    public void setCapacitate(int capacitate) {
        this.capacitate = capacitate;
    }

    public int getOcupare() {
        return ocupare;
    }

    public void setOcupare(int ocupare) {
        this.ocupare = ocupare;
    }

    public double getGradOcupare() {
        return gradOcupare;
    }

    public void setGradOcupare(double gradOcupare) {
        this.gradOcupare = gradOcupare;
    }

    public String getJudetCod() {
        return judetCod;
    }

    public void setJudetCod(String judetCod) {
        this.judetCod = judetCod;
    }

    public String getJudetNume() {
        return judetNume;
    }

    public void setJudetNume(String judetNume) {
        this.judetNume = judetNume;
    }
}
