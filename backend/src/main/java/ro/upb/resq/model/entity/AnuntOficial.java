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
import ro.upb.resq.model.enums.CategorieAnunt;

import java.time.LocalDateTime;

/** Anunț oficial public (adăpostire pe loc, ghid refugiați în limba lor, avertizări, instrucțiuni). */
@Entity
@Table(name = "anunt_oficial")
public class AnuntOficial {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 200)
    private String titlu;

    @Column(nullable = false, length = 2000)
    private String continut;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private CategorieAnunt categorie;

    @Column(nullable = false, length = 8)
    private String limba = "RO";

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "judet_id")
    private Judet judet;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "incident_id")
    private Incident incident;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "autor_id", nullable = false)
    private Utilizator autor;

    @Column(name = "publicat_la", nullable = false)
    private LocalDateTime publicatLa;

    @Column(nullable = false)
    private boolean activ = true;

    protected AnuntOficial() {
    }

    public AnuntOficial(String titlu, String continut, CategorieAnunt categorie, String limba,
                        Judet judet, Incident incident, Utilizator autor) {
        this.titlu = titlu;
        this.continut = continut;
        this.categorie = categorie;
        this.limba = (limba == null || limba.isBlank()) ? "RO" : limba.trim().toUpperCase();
        this.judet = judet;
        this.incident = incident;
        this.autor = autor;
        this.publicatLa = LocalDateTime.now();
        this.activ = true;
    }

    public Long getId() { return id; }
    public String getTitlu() { return titlu; }
    public String getContinut() { return continut; }
    public CategorieAnunt getCategorie() { return categorie; }
    public String getLimba() { return limba; }
    public Judet getJudet() { return judet; }
    public Incident getIncident() { return incident; }
    public Utilizator getAutor() { return autor; }
    public LocalDateTime getPublicatLa() { return publicatLa; }
    public boolean isActiv() { return activ; }
    public void setActiv(boolean activ) { this.activ = activ; }
}
