package ro.upb.resq.model.dto;

import ro.upb.resq.model.entity.CerereAjutor;
import ro.upb.resq.model.entity.Misiune;
import ro.upb.resq.model.enums.NivelUrgenta;
import ro.upb.resq.model.enums.StareVerificare;
import ro.upb.resq.model.enums.StatusMisiune;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

/**
 * O misiune, cu tot ce îi trebuie voluntarului pe teren: adresa, ce duce și de unde.
 * Nu conține codul de confirmare (nici hash-ul lui).
 */
public class MisiuneDto implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;
    private StatusMisiune status;
    private boolean blocata;
    private int incercariRamase;
    private LocalDateTime dataStart;
    private LocalDateTime dataFinalizare;
    private Long cerereId;
    private String codUrmarire;
    private String descriere;
    private String adresa;
    private double latitudine;
    private double longitudine;
    private int nrPersoane;
    private boolean areVulnerabili;
    private boolean areRaniti;
    private NivelUrgenta nivelUrgenta;
    private List<ResursaCerutaDto> resurse;
    private Long adapostId;
    private String adapostNume;
    private String adapostAdresa;
    private Long voluntarId;
    private String voluntarNume;
    private boolean raportatPentruAltcineva;
    private String raportorNume;
    private String raportorContact;
    private String beneficiarNume;
    private StareVerificare stareVerificare;
    private List<RidicareMisiuneDto> ridicari;
    private boolean livrareFaraContact;

    public MisiuneDto() {
    }

    public static MisiuneDto din(Misiune misiune, int maximIncercari) {
        CerereAjutor cerere = misiune.getCerere();
        MisiuneDto dto = new MisiuneDto();
        dto.id = misiune.getId();
        dto.status = misiune.getStatus();
        dto.blocata = misiune.isBlocata();
        dto.incercariRamase = Math.max(0, maximIncercari - cerere.getIncercariConfirmare());
        dto.dataStart = misiune.getDataStart();
        dto.dataFinalizare = misiune.getDataFinalizare();
        dto.cerereId = cerere.getId();
        dto.codUrmarire = cerere.getCodUrmarire();
        dto.descriere = cerere.getDescriere();
        dto.adresa = cerere.getAdresa();
        dto.latitudine = cerere.getLatitudine();
        dto.longitudine = cerere.getLongitudine();
        dto.nrPersoane = cerere.getNrPersoane();
        dto.areVulnerabili = cerere.isAreVulnerabili();
        dto.areRaniti = cerere.isAreRaniti();
        dto.nivelUrgenta = cerere.getNivelUrgenta();
        dto.resurse = cerere.getResurseCerute().stream().map(ResursaCerutaDto::din).toList();
        dto.adapostId = misiune.getAdapost().getId();
        dto.adapostNume = misiune.getAdapost().getNume();
        dto.adapostAdresa = misiune.getAdapost().getAdresa();
        dto.voluntarId = misiune.getVoluntar().getId();
        dto.voluntarNume = misiune.getVoluntar().getUtilizator().getNume();
        dto.raportatPentruAltcineva = cerere.isRaportatPentruAltcineva();
        dto.raportorNume = cerere.getRaportorNume();
        dto.raportorContact = cerere.getRaportorContact();
        dto.beneficiarNume = cerere.getBeneficiarNume();
        dto.stareVerificare = cerere.getStareVerificare();
        dto.livrareFaraContact = misiune.isLivrareFaraContact();
        if (!misiune.getRidicari().isEmpty()) {
            dto.ridicari = misiune.getRidicari().stream().map(RidicareMisiuneDto::din).toList();
        } else {
            dto.ridicari = List.of(new RidicareMisiuneDto(
                    1,
                    misiune.getAdapost().getId(),
                    misiune.getAdapost().getNume(),
                    misiune.getAdapost().getAdresa(),
                    misiune.getAdapost().getJudet() == null ? null : misiune.getAdapost().getJudet().getCod(),
                    0.0,
                    dto.resurse));
        }
        return dto;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public StatusMisiune getStatus() {
        return status;
    }

    public void setStatus(StatusMisiune status) {
        this.status = status;
    }

    public boolean isBlocata() {
        return blocata;
    }

    public void setBlocata(boolean blocata) {
        this.blocata = blocata;
    }

    public int getIncercariRamase() {
        return incercariRamase;
    }

    public void setIncercariRamase(int incercariRamase) {
        this.incercariRamase = incercariRamase;
    }

    public LocalDateTime getDataStart() {
        return dataStart;
    }

    public void setDataStart(LocalDateTime dataStart) {
        this.dataStart = dataStart;
    }

    public LocalDateTime getDataFinalizare() {
        return dataFinalizare;
    }

    public void setDataFinalizare(LocalDateTime dataFinalizare) {
        this.dataFinalizare = dataFinalizare;
    }

    public Long getCerereId() {
        return cerereId;
    }

    public void setCerereId(Long cerereId) {
        this.cerereId = cerereId;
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

    public List<ResursaCerutaDto> getResurse() {
        return resurse;
    }

    public void setResurse(List<ResursaCerutaDto> resurse) {
        this.resurse = resurse;
    }

    public Long getAdapostId() {
        return adapostId;
    }

    public void setAdapostId(Long adapostId) {
        this.adapostId = adapostId;
    }

    public String getAdapostNume() {
        return adapostNume;
    }

    public void setAdapostNume(String adapostNume) {
        this.adapostNume = adapostNume;
    }

    public String getAdapostAdresa() {
        return adapostAdresa;
    }

    public void setAdapostAdresa(String adapostAdresa) {
        this.adapostAdresa = adapostAdresa;
    }

    public Long getVoluntarId() {
        return voluntarId;
    }

    public void setVoluntarId(Long voluntarId) {
        this.voluntarId = voluntarId;
    }

    public String getVoluntarNume() {
        return voluntarNume;
    }

    public void setVoluntarNume(String voluntarNume) {
        this.voluntarNume = voluntarNume;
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

    public StareVerificare getStareVerificare() {
        return stareVerificare;
    }

    public void setStareVerificare(StareVerificare stareVerificare) {
        this.stareVerificare = stareVerificare;
    }

    public List<RidicareMisiuneDto> getRidicari() {
        return ridicari;
    }

    public void setRidicari(List<RidicareMisiuneDto> ridicari) {
        this.ridicari = ridicari;
    }

    public boolean isLivrareFaraContact() {
        return livrareFaraContact;
    }

    public void setLivrareFaraContact(boolean livrareFaraContact) {
        this.livrareFaraContact = livrareFaraContact;
    }
}
