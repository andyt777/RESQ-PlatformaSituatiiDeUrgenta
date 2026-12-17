package ro.upb.resq.model.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import ro.upb.resq.model.enums.NivelUrgenta;
import ro.upb.resq.model.enums.TipCerere;

import static ro.upb.resq.config.Validari.curata;

import java.io.Serial;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/** Formularul public trimis de cetățean. Captcha-ul și câmpul capcană se adaugă în Etapa 3. */
public class CerereRequest implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @NotBlank(message = "descrierea este obligatorie")
    @Size(min = 10, max = 2000, message = "descrierea are între 10 și 2000 de caractere")
    private String descriere;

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

    @Min(value = 1, message = "numărul de persoane trebuie să fie cel puțin 1")
    @Max(value = 1000, message = "numărul de persoane este prea mare")
    private int nrPersoane = 1;

    private boolean areVulnerabili;

    private boolean areRaniti;

    @NotNull(message = "nivelul de urgență este obligatoriu")
    private NivelUrgenta nivelUrgenta;

    @NotBlank(message = "codul județului este obligatoriu")
    private String judetCod;

    @NotEmpty(message = "alege cel puțin o resursă necesară")
    @Size(max = 20, message = "prea multe resurse într-o singură cerere")
    private List<@Valid @NotNull ResursaCerutaRequest> resurse = new ArrayList<>();

    /** Id-ul întrebării primite de la GET /api/captcha. */
    @Size(max = 64, message = "id-ul captcha este invalid")
    private String captchaId;

    private Integer captchaRaspuns;

    /**
     * Câmp capcană (honeypot): în formular este ascuns, deci un om îl lasă gol.
     * Roboții care completează toate câmpurile se dau de gol.
     */
    @Size(max = 200)
    private String website;

    /** Consimțământ GDPR pe formularul cetățeanului (null permis pentru clienții existenți; false respins). */
    private Boolean consimtamantGdpr;

    /** Bifa „Trimit pentru un vecin / o rudă fără telefon”. */
    private boolean raportatPentruAltcineva;

    @Size(max = 100, message = "numele raportorului are cel mult 100 de caractere")
    private String raportorNume;

    @Size(max = 100, message = "contactul raportorului are cel mult 100 de caractere")
    private String raportorContact;

    @Size(max = 100, message = "numele beneficiarului are cel mult 100 de caractere")
    private String beneficiarNume;
    private boolean extragereAiFolosita;
    private TipCerere tipCerere = TipCerere.PROVIZII;

    public CerereRequest() {
    }

    public TipCerere getTipCerere() {
        return tipCerere == null ? TipCerere.PROVIZII : tipCerere;
    }

    public void setTipCerere(TipCerere tipCerere) {
        this.tipCerere = tipCerere == null ? TipCerere.PROVIZII : tipCerere;
    }

    public String getCaptchaId() {
        return captchaId;
    }

    public void setCaptchaId(String captchaId) {
        this.captchaId = captchaId;
    }

    public Integer getCaptchaRaspuns() {
        return captchaRaspuns;
    }

    public void setCaptchaRaspuns(Integer captchaRaspuns) {
        this.captchaRaspuns = captchaRaspuns;
    }

    public String getWebsite() {
        return website;
    }

    public void setWebsite(String website) {
        this.website = website;
    }

    public String getDescriere() {
        return descriere;
    }

    public void setDescriere(String descriere) {
        this.descriere = curata(descriere);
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

    public int getNrPersoane() {
        return nrPersoane;
    }

    public void setNrPersoane(int nrPersoane) {
        this.nrPersoane = nrPersoane;
    }

    public boolean isAreVulnerabili() {
        return areVulnerabili;
    }

    public void setAreVulnerabili(boolean areVulnerabili) {
        this.areVulnerabili = areVulnerabili;
    }

    public boolean isAreRaniti() {
        return areRaniti;
    }

    public void setAreRaniti(boolean areRaniti) {
        this.areRaniti = areRaniti;
    }

    public NivelUrgenta getNivelUrgenta() {
        return nivelUrgenta;
    }

    public void setNivelUrgenta(NivelUrgenta nivelUrgenta) {
        this.nivelUrgenta = nivelUrgenta;
    }

    public String getJudetCod() {
        return judetCod;
    }

    public void setJudetCod(String judetCod) {
        this.judetCod = curata(judetCod);
    }

    public List<ResursaCerutaRequest> getResurse() {
        return resurse;
    }

    public void setResurse(List<ResursaCerutaRequest> resurse) {
        this.resurse = resurse;
    }

    public Boolean getConsimtamantGdpr() {
        return consimtamantGdpr;
    }

    public void setConsimtamantGdpr(Boolean consimtamantGdpr) {
        this.consimtamantGdpr = consimtamantGdpr;
    }

    public boolean isRaportatPentruAltcineva() {
        return raportatPentruAltcineva;
    }

    public void setRaportatPentruAltcineva(boolean raportatPentruAltcineva) {
        this.raportatPentruAltcineva = raportatPentruAltcineva;
    }

    public String getRaportorNume() {
        return raportorNume;
    }

    public void setRaportorNume(String raportorNume) {
        this.raportorNume = curata(raportorNume);
    }

    public String getRaportorContact() {
        return raportorContact;
    }

    public void setRaportorContact(String raportorContact) {
        this.raportorContact = curata(raportorContact);
    }

    public String getBeneficiarNume() {
        return beneficiarNume;
    }

    public void setBeneficiarNume(String beneficiarNume) {
        this.beneficiarNume = curata(beneficiarNume);
    }

    public boolean isExtragereAiFolosita() {
        return extragereAiFolosita;
    }

    public void setExtragereAiFolosita(boolean extragereAiFolosita) {
        this.extragereAiFolosita = extragereAiFolosita;
    }
}
