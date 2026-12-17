package ro.upb.resq.model.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/** Promisiune de donație pe interval orar (împotriva blocării depozitelor — „al doilea dezastru”). */
@Entity
@Table(name = "promisiune_donatie")
public class PromisiuneDonatie {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "donator_nume", nullable = false, length = 120)
    private String donatorNume;

    @Column(name = "donator_contact", nullable = false, length = 120)
    private String donatorContact;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "adapost_id", nullable = false)
    private Adapost adapost;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "resursa_id", nullable = false)
    private Resursa resursa;

    @Column(nullable = false)
    private int cantitate;

    @Column(name = "interval_start", nullable = false)
    private LocalDateTime intervalStart;

    @Column(name = "interval_sfarsit", nullable = false)
    private LocalDateTime intervalSfarsit;

    @Column(nullable = false, length = 20)
    private String stare = "PROGRAMATA";

    @Column(name = "creata_la", nullable = false)
    private LocalDateTime creataLa;

    protected PromisiuneDonatie() {
    }

    public PromisiuneDonatie(String donatorNume, String donatorContact, Adapost adapost, Resursa resursa,
                             int cantitate, LocalDateTime intervalStart, LocalDateTime intervalSfarsit) {
        this.donatorNume = donatorNume;
        this.donatorContact = donatorContact;
        this.adapost = adapost;
        this.resursa = resursa;
        this.cantitate = Math.max(1, cantitate);
        this.intervalStart = intervalStart;
        this.intervalSfarsit = intervalSfarsit;
        this.stare = "PROGRAMATA";
        this.creataLa = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public String getDonatorNume() { return donatorNume; }
    public String getDonatorContact() { return donatorContact; }
    public Adapost getAdapost() { return adapost; }
    public Resursa getResursa() { return resursa; }
    public int getCantitate() { return cantitate; }
    public LocalDateTime getIntervalStart() { return intervalStart; }
    public LocalDateTime getIntervalSfarsit() { return intervalSfarsit; }
    public String getStare() { return stare; }
    public void setStare(String stare) { this.stare = stare; }
    public LocalDateTime getCreataLa() { return creataLa; }
}
