package ro.upb.resq.model.entity;

import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorColumn;
import jakarta.persistence.DiscriminatorType;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Inheritance;
import jakarta.persistence.InheritanceType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.Proxy;
import ro.upb.resq.model.enums.StareFacilitate;

import java.time.LocalDateTime;

/**
 * Facilități critice — ierarhie sigilată (Java 21 sealed) cu moștenire JPA SINGLE_TABLE,
 * similar cu {@link Resursa} (IMPLEMENTARE.md — Etapa 6).
 */
@Entity
@Proxy(lazy = false)
@SuppressWarnings("deprecation")
@Table(name = "facilitate_critica")
@Inheritance(strategy = InheritanceType.SINGLE_TABLE)
@DiscriminatorColumn(name = "tip", discriminatorType = DiscriminatorType.STRING, length = 25)
public abstract sealed class FacilitateCritica
        permits Spital, PunctDistributie, CentruTermic, PunctIncarcare {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 150)
    private String nume;

    @Column(nullable = false, length = 255)
    private String adresa;

    @Column(nullable = false)
    private double latitudine;

    @Column(nullable = false)
    private double longitudine;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "judet_id", nullable = false)
    private Judet judet;

    @Column(nullable = false)
    private int capacitate;

    @Column(nullable = false)
    private int ocupare;

    @Column(nullable = false, length = 100)
    private String program;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StareFacilitate stare = StareFacilitate.NORMAL;

    @Column(length = 100)
    private String contact;

    @Column(name = "actualizat_la", nullable = false)
    private LocalDateTime actualizatLa;

    protected FacilitateCritica() {
    }

    protected FacilitateCritica(String nume, String adresa, double latitudine, double longitudine,
                                Judet judet, int capacitate, String program, String contact) {
        this.nume = nume;
        this.adresa = adresa;
        this.latitudine = latitudine;
        this.longitudine = longitudine;
        this.judet = judet;
        this.capacitate = Math.max(0, capacitate);
        this.ocupare = 0;
        this.program = (program == null || program.isBlank()) ? "Non-stop (24/7)" : program.trim();
        this.stare = StareFacilitate.NORMAL;
        this.contact = contact;
        this.actualizatLa = LocalDateTime.now();
    }

    public abstract String getTip();

    public abstract String rezumatSpecific();

    /** Pattern matching exhaustiv (Java 21) pe ierarhia sigilată FacilitateCritica. */
    public static String descriePeHarta(FacilitateCritica f) {
        return switch (f) {
            case Spital s -> "Spital (" + s.getPaturiLibere() + "/" + s.getPaturiTotale()
                    + " paturi libere, ATI " + s.getPaturiAtiLibere() + "/" + s.getPaturiAtiTotale() + ")";
            case PunctDistributie p -> "Punct distribuție: "
                    + (p.getResurseDisponibile() == null ? "resurse de bază" : p.getResurseDisponibile());
            case CentruTermic c -> "Centru termic (" + c.getModTermic() + ", "
                    + f.getOcupare() + "/" + f.getCapacitate() + " locuri)";
            case PunctIncarcare i -> "Punct încărcare (" + i.getPrizeDisponibile() + " prize"
                    + (i.isGeneratorActiv() ? ", generator activ" : "") + ")";
        };
    }

    public Long getId() { return id; }
    public String getNume() { return nume; }
    public void setNume(String nume) { this.nume = nume; }
    public String getAdresa() { return adresa; }
    public void setAdresa(String adresa) { this.adresa = adresa; }
    public double getLatitudine() { return latitudine; }
    public void setLatitudine(double latitudine) { this.latitudine = latitudine; }
    public double getLongitudine() { return longitudine; }
    public void setLongitudine(double longitudine) { this.longitudine = longitudine; }
    public Judet getJudet() { return judet; }
    public void setJudet(Judet judet) { this.judet = judet; }
    public int getCapacitate() { return capacitate; }
    public void setCapacitate(int capacitate) { this.capacitate = Math.max(0, capacitate); }
    public int getOcupare() { return ocupare; }
    public void setOcupare(int ocupare) { this.ocupare = Math.max(0, ocupare); }
    public String getProgram() { return program; }
    public void setProgram(String program) { this.program = program; }
    public StareFacilitate getStare() { return stare; }
    public void setStare(StareFacilitate stare) { this.stare = stare; }
    public String getContact() { return contact; }
    public void setContact(String contact) { this.contact = contact; }
    public LocalDateTime getActualizatLa() { return actualizatLa; }
    public void setActualizatLa(LocalDateTime actualizatLa) { this.actualizatLa = actualizatLa; }
}
