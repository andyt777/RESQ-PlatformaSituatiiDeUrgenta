package ro.upb.resq.model.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import ro.upb.resq.model.enums.StareCladire;

import java.time.LocalDateTime;

/** Evaluare structurală a unei clădiri sau a unui adăpost de către un inginer structurist (rol INGINER). */
@Entity
@Table(name = "evaluare_cladire")
public class EvaluareCladire {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 255)
    private String adresa;

    @Column(nullable = false)
    private double latitudine;

    @Column(nullable = false)
    private double longitudine;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "judet_id", nullable = false)
    private Judet judet;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "adapost_id")
    private Adapost adapost;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StareCladire stare;

    @Column(nullable = false, length = 1000)
    private String observatii;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "inginer_id", nullable = false)
    private Utilizator inginer;

    @Column(name = "evaluata_la", nullable = false)
    private LocalDateTime evaluataLa;

    protected EvaluareCladire() {
    }

    public EvaluareCladire(String adresa, double latitudine, double longitudine, Judet judet,
                           Adapost adapost, StareCladire stare, String observatii, Utilizator inginer) {
        this.adresa = adresa;
        this.latitudine = latitudine;
        this.longitudine = longitudine;
        this.judet = judet;
        this.adapost = adapost;
        this.stare = stare;
        this.observatii = observatii;
        this.inginer = inginer;
        this.evaluataLa = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public String getAdresa() { return adresa; }
    public double getLatitudine() { return latitudine; }
    public double getLongitudine() { return longitudine; }
    public Judet getJudet() { return judet; }
    public Adapost getAdapost() { return adapost; }
    public StareCladire getStare() { return stare; }
    public String getObservatii() { return observatii; }
    public Utilizator getInginer() { return inginer; }
    public LocalDateTime getEvaluataLa() { return evaluataLa; }
}
