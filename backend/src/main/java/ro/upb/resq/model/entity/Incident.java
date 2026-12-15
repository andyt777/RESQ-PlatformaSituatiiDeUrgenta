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
import ro.upb.resq.model.enums.StareIncident;
import ro.upb.resq.model.enums.TipIncident;

import java.time.LocalDateTime;

/**
 * Incident major coordonat în ResQ (ex. „Inundații Galați — septembrie 2024”).
 * Grupează cererile din perimetrul geografic și straturile de hartă asociate.
 */
@Entity
@Table(name = "incident")
public class Incident {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private TipIncident tip;

    @Column(nullable = false, length = 150)
    private String nume;

    @Column(length = 1000)
    private String descriere;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "judet_id", nullable = false)
    private Judet judet;

    /** Poligon GeoJSON (type=Polygon) ce definește aria geografică a incidentului. */
    @Column(name = "poligon_geojson", nullable = false, length = 8000)
    private String poligonGeojson;

    @Column(nullable = false)
    private LocalDateTime inceput;

    @Column
    private LocalDateTime sfarsit;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 15)
    private StareIncident stare;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "creat_de_id")
    private Utilizator creatDe;

    protected Incident() {
    }

    public Incident(TipIncident tip, String nume, String descriere, Judet judet,
                    String poligonGeojson, Utilizator creatDe) {
        this.tip = tip;
        this.nume = nume;
        this.descriere = descriere;
        this.judet = judet;
        this.poligonGeojson = poligonGeojson;
        this.inceput = LocalDateTime.now();
        this.stare = StareIncident.ACTIV;
        this.creatDe = creatDe;
    }

    /** Închide incidentul activ și marchează momentul de final. */
    public void inchide(LocalDateTime moment) {
        if (this.stare == StareIncident.INCHIS) {
            throw new IllegalStateException("Incidentul este deja închis.");
        }
        this.stare = StareIncident.INCHIS;
        this.sfarsit = moment;
    }

    public Long getId() {
        return id;
    }

    public TipIncident getTip() {
        return tip;
    }

    public void setTip(TipIncident tip) {
        this.tip = tip;
    }

    public String getNume() {
        return nume;
    }

    public void setNume(String nume) {
        this.nume = nume;
    }

    public String getDescriere() {
        return descriere;
    }

    public void setDescriere(String descriere) {
        this.descriere = descriere;
    }

    public Judet getJudet() {
        return judet;
    }

    public void setJudet(Judet judet) {
        this.judet = judet;
    }

    public String getPoligonGeojson() {
        return poligonGeojson;
    }

    public void setPoligonGeojson(String poligonGeojson) {
        this.poligonGeojson = poligonGeojson;
    }

    public LocalDateTime getInceput() {
        return inceput;
    }

    public void setInceput(LocalDateTime inceput) {
        this.inceput = inceput;
    }

    public LocalDateTime getSfarsit() {
        return sfarsit;
    }

    public void setSfarsit(LocalDateTime sfarsit) {
        this.sfarsit = sfarsit;
    }

    public StareIncident getStare() {
        return stare;
    }

    public void setStare(StareIncident stare) {
        this.stare = stare;
    }

    public Utilizator getCreatDe() {
        return creatDe;
    }

    public void setCreatDe(Utilizator creatDe) {
        this.creatDe = creatDe;
    }
}
