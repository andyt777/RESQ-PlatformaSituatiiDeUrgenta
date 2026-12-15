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
import ro.upb.resq.model.enums.TipZonaHarta;

import java.time.LocalDateTime;

/**
 * Zonă desenată de coordonator pe harta unui incident: zonă inundată, evacuare,
 * perimetru de excludere sau drum blocat (poligon ori polilinie GeoJSON).
 */
@Entity
@Table(name = "zona_harta")
public class ZonaHarta {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 25)
    private TipZonaHarta tip;

    @Column(nullable = false, length = 150)
    private String nume;

    @Column(length = 500)
    private String descriere;

    @Column(name = "geometrie_geojson", nullable = false, length = 8000)
    private String geometrieGeojson;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "incident_id", nullable = false)
    private Incident incident;

    @Column(name = "creata_la", nullable = false)
    private LocalDateTime creataLa;

    protected ZonaHarta() {
    }

    public ZonaHarta(TipZonaHarta tip, String nume, String descriere,
                     String geometrieGeojson, Incident incident) {
        this.tip = tip;
        this.nume = nume;
        this.descriere = descriere;
        this.geometrieGeojson = geometrieGeojson;
        this.incident = incident;
        this.creataLa = LocalDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public TipZonaHarta getTip() {
        return tip;
    }

    public void setTip(TipZonaHarta tip) {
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

    public String getGeometrieGeojson() {
        return geometrieGeojson;
    }

    public void setGeometrieGeojson(String geometrieGeojson) {
        this.geometrieGeojson = geometrieGeojson;
    }

    public Incident getIncident() {
        return incident;
    }

    public void setIncident(Incident incident) {
        this.incident = incident;
    }

    public LocalDateTime getCreataLa() {
        return creataLa;
    }
}
