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

/** Evidența persoanelor dispărute — acces controlat pe roluri (COORDONATOR, ADMIN, PARTENER). */
@Entity
@Table(name = "persoana_disparuta")
public class PersoanaDisparuta {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Convert(converter = CriptareCampConverter.class)
    @Column(name = "nume_complet", nullable = false, length = 500)
    private String numeComplet;

    private Integer varsta;

    @Convert(converter = CriptareCampConverter.class)
    @Column(name = "ultima_locatie", nullable = false, length = 1000)
    private String ultimaLocatie;

    @Convert(converter = CriptareCampConverter.class)
    @Column(length = 2000)
    private String semnalmente;

    @Convert(converter = CriptareCampConverter.class)
    @Column(name = "contact_apartinator", nullable = false, length = 500)
    private String contactApartinator;

    @Column(nullable = false, length = 20)
    private String stare = "CAUTATA";

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "judet_id", nullable = false)
    private Judet judet;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "incident_id")
    private Incident incident;

    @Column(name = "raportata_la", nullable = false)
    private LocalDateTime raportataLa;

    @Column(name = "gasita_la")
    private LocalDateTime gasitaLa;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "actualizata_de_id")
    private Utilizator actualizataDe;

    protected PersoanaDisparuta() {
    }

    public PersoanaDisparuta(String numeComplet, Integer varsta, String ultimaLocatie,
                             String semnalmente, String contactApartinator, Judet judet, Incident incident) {
        this.numeComplet = numeComplet;
        this.varsta = varsta;
        this.ultimaLocatie = ultimaLocatie;
        this.semnalmente = semnalmente;
        this.contactApartinator = contactApartinator;
        this.judet = judet;
        this.incident = incident;
        this.stare = "CAUTATA";
        this.raportataLa = LocalDateTime.now();
    }

    public void marcheazaGasita(Utilizator operator) {
        this.stare = "GASITA";
        this.gasitaLa = LocalDateTime.now();
        this.actualizataDe = operator;
    }

    public Long getId() { return id; }
    public String getNumeComplet() { return numeComplet; }
    public Integer getVarsta() { return varsta; }
    public String getUltimaLocatie() { return ultimaLocatie; }
    public String getSemnalmente() { return semnalmente; }
    public String getContactApartinator() { return contactApartinator; }
    public String getStare() { return stare; }
    public Judet getJudet() { return judet; }
    public Incident getIncident() { return incident; }
    public LocalDateTime getRaportataLa() { return raportataLa; }
    public LocalDateTime getGasitaLa() { return gasitaLa; }
}
