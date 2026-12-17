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

/** Faza de refacere post-incident: evaluarea pagubelor și nevoile pe termen lung. */
@Entity
@Table(name = "paguba_refacere")
public class PagubaRefacere {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "incident_id", nullable = false)
    private Incident incident;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "judet_id", nullable = false)
    private Judet judet;

    @Column(nullable = false, length = 255)
    private String locatie;

    @Column(nullable = false, length = 30)
    private String categorie;

    @Column(nullable = false, length = 20)
    private String severitate;

    @Column(nullable = false, length = 1000)
    private String descriere;

    @Column(name = "nevoie_termen_lung", nullable = false, length = 500)
    private String nevoieTermenLung;

    @Column(name = "estimare_cost_ron")
    private Long estimareCostRon;

    @Column(nullable = false, length = 20)
    private String stare = "EVALUATA";

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "raportat_de_id", nullable = false)
    private Utilizator raportatDe;

    @Column(name = "creat_la", nullable = false)
    private LocalDateTime creatLa;

    protected PagubaRefacere() {
    }

    public PagubaRefacere(Incident incident, Judet judet, String locatie, String categorie, String severitate,
                          String descriere, String nevoieTermenLung, Long estimareCostRon, Utilizator raportatDe) {
        this.incident = incident;
        this.judet = judet;
        this.locatie = locatie;
        this.categorie = categorie;
        this.severitate = severitate;
        this.descriere = descriere;
        this.nevoieTermenLung = nevoieTermenLung;
        this.estimareCostRon = estimareCostRon;
        this.stare = "EVALUATA";
        this.raportatDe = raportatDe;
        this.creatLa = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public Incident getIncident() { return incident; }
    public Judet getJudet() { return judet; }
    public String getLocatie() { return locatie; }
    public String getCategorie() { return categorie; }
    public String getSeveritate() { return severitate; }
    public String getDescriere() { return descriere; }
    public String getNevoieTermenLung() { return nevoieTermenLung; }
    public Long getEstimareCostRon() { return estimareCostRon; }
    public String getStare() { return stare; }
    public void setStare(String stare) { this.stare = stare; }
    public Utilizator getRaportatDe() { return raportatDe; }
    public LocalDateTime getCreatLa() { return creatLa; }
}
