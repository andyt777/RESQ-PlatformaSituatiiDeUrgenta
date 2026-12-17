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

/** Ofertă de donație (separată strict de nevoile verificate din depozite și cereri). */
@Entity
@Table(name = "oferta_donatie")
public class OfertaDonatie {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "donator_nume", nullable = false, length = 120)
    private String donatorNume;

    @Column(name = "donator_contact", nullable = false, length = 120)
    private String donatorContact;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "resursa_id", nullable = false)
    private Resursa resursa;

    @Column(nullable = false)
    private int cantitate;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "judet_id", nullable = false)
    private Judet judet;

    @Column(length = 500)
    private String observatii;

    @Column(nullable = false, length = 20)
    private String stare = "DISPONIBILA";

    @Column(name = "creata_la", nullable = false)
    private LocalDateTime creataLa;

    protected OfertaDonatie() {
    }

    public OfertaDonatie(String donatorNume, String donatorContact, Resursa resursa,
                         int cantitate, Judet judet, String observatii) {
        this.donatorNume = donatorNume;
        this.donatorContact = donatorContact;
        this.resursa = resursa;
        this.cantitate = Math.max(1, cantitate);
        this.judet = judet;
        this.observatii = observatii;
        this.stare = "DISPONIBILA";
        this.creataLa = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public String getDonatorNume() { return donatorNume; }
    public String getDonatorContact() { return donatorContact; }
    public Resursa getResursa() { return resursa; }
    public int getCantitate() { return cantitate; }
    public Judet getJudet() { return judet; }
    public String getObservatii() { return observatii; }
    public String getStare() { return stare; }
    public void setStare(String stare) { this.stare = stare; }
    public LocalDateTime getCreataLa() { return creataLa; }
}
