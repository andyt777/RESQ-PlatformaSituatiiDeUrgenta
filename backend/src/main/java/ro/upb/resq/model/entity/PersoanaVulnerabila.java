package ro.upb.resq.model.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import ro.upb.resq.security.CriptareCampConverter;

import java.time.LocalDateTime;

/** Registrul persoanelor vulnerabile (cu consimțământ explicit GDPR), contactate primele la un incident. */
@Entity
@Table(name = "persoana_vulnerabila")
public class PersoanaVulnerabila {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Convert(converter = CriptareCampConverter.class)
    @Column(nullable = false, length = 500)
    private String nume;

    @Convert(converter = CriptareCampConverter.class)
    @Column(nullable = false, length = 1000)
    private String adresa;

    @Convert(converter = CriptareCampConverter.class)
    @Column(nullable = false, length = 255)
    private String telefon;

    @Convert(converter = CriptareCampConverter.class)
    @Column(name = "nevoi_speciale", nullable = false, length = 1000)
    private String nevoiSpeciale;

    @Column(nullable = false)
    private double latitudine;

    @Column(nullable = false)
    private double longitudine;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "judet_id", nullable = false)
    private Judet judet;

    @Column(name = "consimtamant_gdpr", nullable = false)
    private boolean consimtamantGdpr;

    @Column(name = "data_consimtamant", nullable = false)
    private LocalDateTime dataConsimtamant;

    @Column(nullable = false)
    private boolean contactata;

    @Column(name = "contactata_la")
    private LocalDateTime contactataLa;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "contactata_de_id")
    private Utilizator contactataDe;

    protected PersoanaVulnerabila() {
    }

    public PersoanaVulnerabila(String nume, String adresa, String telefon, String nevoiSpeciale,
                               double latitudine, double longitudine, Judet judet) {
        this.nume = nume;
        this.adresa = adresa;
        this.telefon = telefon;
        this.nevoiSpeciale = nevoiSpeciale;
        this.latitudine = latitudine;
        this.longitudine = longitudine;
        this.judet = judet;
        this.consimtamantGdpr = true;
        this.dataConsimtamant = LocalDateTime.now();
        this.contactata = false;
    }

    public void marcheazaContactata(Utilizator operator) {
        this.contactata = true;
        this.contactataLa = LocalDateTime.now();
        this.contactataDe = operator;
    }

    public Long getId() { return id; }
    public String getNume() { return nume; }
    public String getAdresa() { return adresa; }
    public String getTelefon() { return telefon; }
    public String getNevoiSpeciale() { return nevoiSpeciale; }
    public double getLatitudine() { return latitudine; }
    public double getLongitudine() { return longitudine; }
    public Judet getJudet() { return judet; }
    public boolean isConsimtamantGdpr() { return consimtamantGdpr; }
    public LocalDateTime getDataConsimtamant() { return dataConsimtamant; }
    public boolean isContactata() { return contactata; }
    public LocalDateTime getContactataLa() { return contactataLa; }
}
