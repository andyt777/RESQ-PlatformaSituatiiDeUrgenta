package ro.upb.resq.model.entity;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import ro.upb.resq.model.enums.NivelUrgenta;
import ro.upb.resq.model.enums.StareVerificare;
import ro.upb.resq.model.enums.StatusCerere;
import ro.upb.resq.model.enums.TipCerere;
import ro.upb.resq.security.CriptareCampConverter;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Entity
@Table(name = "cerere_ajutor")
public class CerereAjutor implements Raportabil {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Blocare optimistă: Hibernate o crește la fiecare UPDATE și refuză actualizările pe date vechi. */
    @Version
    @Column(nullable = false)
    private long versiune;

    /** Cod public de urmărire, ex. RQ-7K3P9. */
    @Column(name = "cod_urmarire", nullable = false, unique = true, length = 12)
    private String codUrmarire;

    /** Hash-ul BCrypt al codului de confirmare din 6 cifre. Codul în clar nu se păstrează. */
    @Column(name = "cod_confirmare", nullable = false, length = 100)
    private String codConfirmare;

    @Column(name = "incercari_confirmare", nullable = false)
    private int incercariConfirmare;

    @Convert(converter = CriptareCampConverter.class)
    @Column(nullable = false, length = 4000)
    private String descriere;

    @Convert(converter = CriptareCampConverter.class)
    @Column(nullable = false, length = 1000)
    private String adresa;

    // Coordonatele NU se criptează (PostGIS / hărți / calcul distanțe).
    @Column(nullable = false)
    private double latitudine;

    @Column(nullable = false)
    private double longitudine;

    @Column(name = "anonimizata_la")
    private LocalDateTime anonimizataLa;

    @Column(name = "nr_persoane", nullable = false)
    private int nrPersoane;

    @Column(name = "are_vulnerabili", nullable = false)
    private boolean areVulnerabili;

    @Column(name = "are_raniti", nullable = false)
    private boolean areRaniti;

    @Enumerated(EnumType.STRING)
    @Column(name = "nivel_urgenta", nullable = false, length = 10)
    private NivelUrgenta nivelUrgenta;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 15)
    private StatusCerere status;

    @Column(name = "data_creare", nullable = false)
    private LocalDateTime dataCreare;

    @Column(name = "data_rezolvare")
    private LocalDateTime dataRezolvare;

    // Câmpurile *Ml pot fi null: serviciul ML poate lipsi.
    @Enumerated(EnumType.STRING)
    @Column(name = "nivel_sugerat_ml", length = 10)
    private NivelUrgenta nivelSugeratMl;

    @Column(name = "incredere_prognoza_ml")
    private Double increderePrognozaMl;

    @Column(name = "cuvinte_cheie_ml", length = 500)
    private String cuvinteCheieMl;

    @Column(name = "timp_estimat_minute")
    private Integer timpEstimatMinute;

    // Etapa 1: consimțământ GDPR și raportare pentru un vecin / o rudă fără telefon.
    @Column(name = "consimtamant_gdpr", nullable = false)
    private boolean consimtamantGdpr;

    @Column(name = "data_consimtamant")
    private LocalDateTime dataConsimtamant;

    @Column(name = "raportat_pentru_altcineva", nullable = false)
    private boolean raportatPentruAltcineva;

    @Column(name = "raportor_nume", length = 100)
    private String raportorNume;

    @Column(name = "raportor_contact", length = 100)
    private String raportorContact;

    @Column(name = "beneficiar_nume", length = 100)
    private String beneficiarNume;

    // Etapa 4: limbă detectată, traducere automată în română și marcaj completare asistată AI.
    @Column(name = "limba_detectata", length = 8)
    private String limbaDetectata;

    // Etapa 6: tip cerere (PROVIZII, EVACUARE, SPRIJIN_PSIHOLOGIC, ANIMALE, INSTITUTIONALA) & instituție spital.
    @Enumerated(EnumType.STRING)
    @Column(name = "tip_cerere", nullable = false, length = 25)
    private TipCerere tipCerere = TipCerere.PROVIZII;

    @Column(name = "institutie_nume", length = 150)
    private String institutieNume;

    @Column(name = "traducere_ro", length = 2000)
    private String traducereRo;

    @Column(name = "extragere_ai_folosita", nullable = false)
    private boolean extragereAiFolosita;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "judet_id", nullable = false)
    private Judet judet;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "grup_duplicat_id")
    private GrupDuplicat grupDuplicat;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "incident_id")
    private Incident incident;

    @Enumerated(EnumType.STRING)
    @Column(name = "stare_verificare", nullable = false, length = 25)
    private StareVerificare stareVerificare = StareVerificare.NEVERIFICATA;

    @OneToMany(mappedBy = "cerere", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<ResursaCeruta> resurseCerute = new ArrayList<>();

    protected CerereAjutor() {
    }

    /** Cerere simplă: o persoană, fără vulnerabili sau răniți. */
    public CerereAjutor(String codUrmarire, String codConfirmareCriptat, String descriere,
                        String adresa, double latitudine, double longitudine,
                        NivelUrgenta nivelUrgenta, Judet judet) {
        this(codUrmarire, codConfirmareCriptat, descriere, adresa, latitudine, longitudine,
                1, false, false, nivelUrgenta, judet);
    }

    /** Cerere completă, așa cum vine din formularul public. */
    public CerereAjutor(String codUrmarire, String codConfirmareCriptat, String descriere,
                        String adresa, double latitudine, double longitudine,
                        int nrPersoane, boolean areVulnerabili, boolean areRaniti,
                        NivelUrgenta nivelUrgenta, Judet judet) {
        this.codUrmarire = codUrmarire;
        this.codConfirmare = codConfirmareCriptat;
        this.descriere = descriere;
        this.adresa = adresa;
        this.latitudine = latitudine;
        this.longitudine = longitudine;
        this.nrPersoane = nrPersoane;
        this.areVulnerabili = areVulnerabili;
        this.areRaniti = areRaniti;
        this.nivelUrgenta = nivelUrgenta;
        this.judet = judet;
        this.status = StatusCerere.NOUA;
        this.stareVerificare = StareVerificare.NEVERIFICATA;
        this.dataCreare = LocalDateTime.now();
        this.incercariConfirmare = 0;
    }

    /** Leagă resursa cerută de această cerere (ambele capete ale relației). */
    public void adaugaResursaCeruta(Resursa resursa, int cantitate) {
        resurseCerute.add(new ResursaCeruta(this, resursa, cantitate));
    }

    public boolean areNevoiSpeciale() {
        return areVulnerabili || areRaniti;
    }

    /** Timpul de așteptare de la creare până la momentul dat. */
    public Duration timpAsteptare(LocalDateTime acum) {
        return Duration.between(dataCreare, acum);
    }

    public void inregistreazaIncercareGresita() {
        incercariConfirmare++;
    }

    @Override
    public String etichetaRaport() {
        return codUrmarire + " [" + nivelUrgenta + ", " + status + "]";
    }

    public long getVersiune() {
        return versiune;
    }

    public Long getId() {
        return id;
    }

    public String getCodUrmarire() {
        return codUrmarire;
    }

    /** Hash-ul codului de confirmare; folosit doar intern la verificare. */
    public String getCodConfirmare() {
        return codConfirmare;
    }

    public int getIncercariConfirmare() {
        return incercariConfirmare;
    }

    public void setIncercariConfirmare(int incercariConfirmare) {
        this.incercariConfirmare = incercariConfirmare;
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

    public double getLongitudine() {
        return longitudine;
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

    /** Folosit doar de datele inițiale și de teste, pentru cereri „mai vechi”. */
    public void setDataCreare(LocalDateTime dataCreare) {
        this.dataCreare = dataCreare;
    }

    public LocalDateTime getDataRezolvare() {
        return dataRezolvare;
    }

    public void setDataRezolvare(LocalDateTime dataRezolvare) {
        this.dataRezolvare = dataRezolvare;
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

    public boolean isConsimtamantGdpr() {
        return consimtamantGdpr;
    }

    public void setConsimtamantGdpr(boolean consimtamantGdpr) {
        this.consimtamantGdpr = consimtamantGdpr;
    }

    public LocalDateTime getDataConsimtamant() {
        return dataConsimtamant;
    }

    public void setDataConsimtamant(LocalDateTime dataConsimtamant) {
        this.dataConsimtamant = dataConsimtamant;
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

    @Override
    public Judet getJudet() {
        return judet;
    }

    public void setJudet(Judet judet) {
        this.judet = judet;
    }

    public GrupDuplicat getGrupDuplicat() {
        return grupDuplicat;
    }

    public void setGrupDuplicat(GrupDuplicat grupDuplicat) {
        this.grupDuplicat = grupDuplicat;
    }

    public Incident getIncident() {
        return incident;
    }

    public void setIncident(Incident incident) {
        this.incident = incident;
    }

    public StareVerificare getStareVerificare() {
        return stareVerificare;
    }

    public void setStareVerificare(StareVerificare stareVerificare) {
        this.stareVerificare = stareVerificare;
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

    public TipCerere getTipCerere() {
        return tipCerere == null ? TipCerere.PROVIZII : tipCerere;
    }

    public void setTipCerere(TipCerere tipCerere) {
        this.tipCerere = tipCerere == null ? TipCerere.PROVIZII : tipCerere;
    }

    public String getInstitutieNume() {
        return institutieNume;
    }

    public void setInstitutieNume(String institutieNume) {
        this.institutieNume = institutieNume;
    }

    public LocalDateTime getAnonimizataLa() {
        return anonimizataLa;
    }

    /** Anonimizare după 90 de zile de la rezolvare (retenție GDPR); statisticile rămân intacte. */
    public void anonimizeaza(LocalDateTime moment, String textAnonim) {
        this.descriere = textAnonim;
        this.adresa = textAnonim;
        this.raportorNume = null;
        this.raportorContact = null;
        this.beneficiarNume = null;
        this.latitudine = Math.round(this.latitudine * 100.0) / 100.0;
        this.longitudine = Math.round(this.longitudine * 100.0) / 100.0;
        this.anonimizataLa = moment;
    }

    /** Listă needitabilă din exterior; modificările trec prin adaugaResursaCeruta. */
    public List<ResursaCeruta> getResurseCerute() {
        return Collections.unmodifiableList(resurseCerute);
    }
}
