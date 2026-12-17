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

import java.time.LocalDate;
import java.time.LocalDateTime;

/** Registru 3W (Who does What, Where & When): organizație → localitate → resursă → perioadă. */
@Entity
@Table(name = "acoperire_zona")
public class AcoperireZona {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "organizatie_id", nullable = false)
    private OrganizatiePartener organizatie;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "localitate_id", nullable = false)
    private Localitate localitate;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "resursa_id", nullable = false)
    private Resursa resursa;

    @Column(name = "data_start", nullable = false)
    private LocalDate dataStart;

    @Column(name = "data_sfarsit", nullable = false)
    private LocalDate dataSfarsit;

    @Column(length = 300)
    private String detalii;

    @Column(name = "creata_la", nullable = false)
    private LocalDateTime creataLa;

    protected AcoperireZona() {
    }

    public AcoperireZona(OrganizatiePartener organizatie, Localitate localitate, Resursa resursa,
                         LocalDate dataStart, LocalDate dataSfarsit, String detalii) {
        this.organizatie = organizatie;
        this.localitate = localitate;
        this.resursa = resursa;
        this.dataStart = dataStart;
        this.dataSfarsit = dataSfarsit;
        this.detalii = detalii;
        this.creataLa = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public OrganizatiePartener getOrganizatie() { return organizatie; }
    public Localitate getLocalitate() { return localitate; }
    public Resursa getResursa() { return resursa; }
    public LocalDate getDataStart() { return dataStart; }
    public LocalDate getDataSfarsit() { return dataSfarsit; }
    public String getDetalii() { return detalii; }
    public LocalDateTime getCreataLa() { return creataLa; }
}
