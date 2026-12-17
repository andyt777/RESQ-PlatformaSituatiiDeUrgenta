package ro.upb.resq.model.dto;

import ro.upb.resq.model.entity.CerereAjutor;
import ro.upb.resq.model.enums.NivelUrgenta;
import ro.upb.resq.model.enums.StareVerificare;
import ro.upb.resq.model.enums.StatusCerere;
import ro.upb.resq.model.enums.TipCerere;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

/** O cerere așa cum o vede coordonatorul în coadă: cu scorul și sugestia ML (dacă există). */
public class CerereCoadaDto implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;
    private String codUrmarire;
    private String descriere;
    private String adresa;
    private double latitudine;
    private double longitudine;
    private int nrPersoane;
    private boolean areVulnerabili;
    private boolean areRaniti;
    private NivelUrgenta nivelUrgenta;
    private StatusCerere status;
    private LocalDateTime dataCreare;
    private long minuteAsteptare;
    private double scor;
    private String judetCod;
    private Long grupDuplicatId;
    private List<ResursaCerutaDto> resurse;
    // Sugestiile ML: null când serviciul ML lipsește. Interfața le marchează ca „sugestie AI”.
    private NivelUrgenta nivelSugeratMl;
    private Double increderePrognozaMl;
    private String cuvinteCheieMl;
    private Integer timpEstimatMinute;
    private boolean raportatPentruAltcineva;
    private String raportorNume;
    private String raportorContact;
    private String beneficiarNume;
    private Long incidentId;
    private String incidentNume;
    private StareVerificare stareVerificare;
    private DescompunereScorDto descompunereScor;
    private String limbaDetectata;
    private String traducereRo;
    private boolean extragereAiFolosita;
    private TipCerere tipCerere;
    private String institutieNume;

    public CerereCoadaDto() {
    }

    public static CerereCoadaDto din(CerereAjutor cerere, double scor, long minuteAsteptare) {
        return din(cerere, scor, minuteAsteptare, null);
    }

    public static CerereCoadaDto din(CerereAjutor cerere, double scor, long minuteAsteptare,
                                     DescompunereScorDto descompunereScor) {
        CerereCoadaDto dto = new CerereCoadaDto();
        dto.id = cerere.getId();
        dto.codUrmarire = cerere.getCodUrmarire();
        dto.descriere = cerere.getDescriere();
        dto.adresa = cerere.getAdresa();
        dto.latitudine = cerere.getLatitudine();
        dto.longitudine = cerere.getLongitudine();
        dto.nrPersoane = cerere.getNrPersoane();
        dto.areVulnerabili = cerere.isAreVulnerabili();
        dto.areRaniti = cerere.isAreRaniti();
        dto.nivelUrgenta = cerere.getNivelUrgenta();
        dto.status = cerere.getStatus();
        dto.dataCreare = cerere.getDataCreare();
        dto.minuteAsteptare = minuteAsteptare;
        dto.scor = scor;
        dto.judetCod = cerere.getJudet().getCod();
        dto.grupDuplicatId = cerere.getGrupDuplicat() == null ? null : cerere.getGrupDuplicat().getId();
        dto.resurse = cerere.getResurseCerute().stream().map(ResursaCerutaDto::din).toList();
        dto.nivelSugeratMl = cerere.getNivelSugeratMl();
        dto.increderePrognozaMl = cerere.getIncrederePrognozaMl();
        dto.cuvinteCheieMl = cerere.getCuvinteCheieMl();
        dto.timpEstimatMinute = cerere.getTimpEstimatMinute();
        dto.raportatPentruAltcineva = cerere.isRaportatPentruAltcineva();
        dto.raportorNume = cerere.getRaportorNume();
        dto.raportorContact = cerere.getRaportorContact();
        dto.beneficiarNume = cerere.getBeneficiarNume();
        dto.incidentId = cerere.getIncident() == null ? null : cerere.getIncident().getId();
        dto.incidentNume = cerere.getIncident() == null ? null : cerere.getIncident().getNume();
        dto.stareVerificare = cerere.getStareVerificare();
        dto.descompunereScor = descompunereScor;
        dto.limbaDetectata = cerere.getLimbaDetectata();
        dto.traducereRo = cerere.getTraducereRo();
        dto.extragereAiFolosita = cerere.isExtragereAiFolosita();
        dto.tipCerere = cerere.getTipCerere();
        dto.institutieNume = cerere.getInstitutieNume();
        return dto;
    }

    public TipCerere getTipCerere() { return tipCerere; }
    public void setTipCerere(TipCerere tipCerere) { this.tipCerere = tipCerere; }
    public String getInstitutieNume() { return institutieNume; }
    public void setInstitutieNume(String institutieNume) { this.institutieNume = institutieNume; }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getCodUrmarire() {
        return codUrmarire;
    }

    public void setCodUrmarire(String codUrmarire) {
        this.codUrmarire = codUrmarire;
    }

    public String getDescriere() {
        return descriere;
    }

    public void setDescriere(String descriere) {
        this.descriere = descriere;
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

    public StatusCerere getStatus() {
        return status;
    }

    public void setStatus(StatusCerere status) {
        this.status = status;
    }

    public LocalDateTime getDataCreare() {
        return dataCreare;
    }

    public void setDataCreare(LocalDateTime dataCreare) {
        this.dataCreare = dataCreare;
    }

    public long getMinuteAsteptare() {
        return minuteAsteptare;
    }

    public void setMinuteAsteptare(long minuteAsteptare) {
        this.minuteAsteptare = minuteAsteptare;
    }

    public double getScor() {
        return scor;
    }

    public void setScor(double scor) {
        this.scor = scor;
    }

    public String getJudetCod() {
        return judetCod;
    }

    public void setJudetCod(String judetCod) {
        this.judetCod = judetCod;
    }

    public Long getGrupDuplicatId() {
        return grupDuplicatId;
    }

    public void setGrupDuplicatId(Long grupDuplicatId) {
        this.grupDuplicatId = grupDuplicatId;
    }

    public List<ResursaCerutaDto> getResurse() {
        return resurse;
    }

    public void setResurse(List<ResursaCerutaDto> resurse) {
        this.resurse = resurse;
    }

    public NivelUrgenta getNivelSugeratMl() {
        return nivelSugeratMl;
    }

    public void setNivelSugeratMl(NivelUrgenta nivelSugeratMl) {
        this.nivelSugeratMl = nivelSugeratMl;
    }

    public Double getIncrederePrognozaMl() {
        return increderePrognozaMl;
    }

    public void setIncrederePrognozaMl(Double increderePrognozaMl) {
        this.increderePrognozaMl = increderePrognozaMl;
    }

    public String getCuvinteCheieMl() {
        return cuvinteCheieMl;
    }

    public void setCuvinteCheieMl(String cuvinteCheieMl) {
        this.cuvinteCheieMl = cuvinteCheieMl;
    }

    public Integer getTimpEstimatMinute() {
        return timpEstimatMinute;
    }

    public void setTimpEstimatMinute(Integer timpEstimatMinute) {
        this.timpEstimatMinute = timpEstimatMinute;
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
        this.raportorNume = raportorNume;
    }

    public String getRaportorContact() {
        return raportorContact;
    }

    public void setRaportorContact(String raportorContact) {
        this.raportorContact = raportorContact;
    }

    public String getBeneficiarNume() {
        return beneficiarNume;
    }

    public void setBeneficiarNume(String beneficiarNume) {
        this.beneficiarNume = beneficiarNume;
    }

    public Long getIncidentId() {
        return incidentId;
    }

    public void setIncidentId(Long incidentId) {
        this.incidentId = incidentId;
    }

    public String getIncidentNume() {
        return incidentNume;
    }

    public void setIncidentNume(String incidentNume) {
        this.incidentNume = incidentNume;
    }

    public StareVerificare getStareVerificare() {
        return stareVerificare;
    }

    public void setStareVerificare(StareVerificare stareVerificare) {
        this.stareVerificare = stareVerificare;
    }

    public DescompunereScorDto getDescompunereScor() {
        return descompunereScor;
    }

    public void setDescompunereScor(DescompunereScorDto descompunereScor) {
        this.descompunereScor = descompunereScor;
    }

    public String getLimbaDetectata() {
        return limbaDetectata;
    }

    public void setLimbaDetectata(String limbaDetectata) {
        this.limbaDetectata = limbaDetectata;
    }

    public String getTraducereRo() {
        return traducereRo;
    }

    public void setTraducereRo(String traducereRo) {
        this.traducereRo = traducereRo;
    }

    public boolean isExtragereAiFolosita() {
        return extragereAiFolosita;
    }

    public void setExtragereAiFolosita(boolean extragereAiFolosita) {
        this.extragereAiFolosita = extragereAiFolosita;
    }
}
