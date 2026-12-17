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

/** Avertizare meteo publică preluată pentru pregătirea stocurilor și alertarea preventivă. */
@Entity
@Table(name = "avertizare_meteo")
public class AvertizareMeteo {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "judet_id", nullable = false)
    private Judet judet;

    @Column(name = "cod_culoare", nullable = false, length = 15)
    private String codCuloare;

    @Column(nullable = false, length = 120)
    private String fenomen;

    @Column(nullable = false, length = 500)
    private String mesaj;

    @Column(nullable = false, length = 60)
    private String sursa;

    @Column(name = "valabila_de", nullable = false)
    private LocalDateTime valabilaDe;

    @Column(name = "valabila_pana", nullable = false)
    private LocalDateTime valabilaPana;

    @Column(name = "preluata_la", nullable = false)
    private LocalDateTime preluataLa;

    @Column(nullable = false)
    private boolean activa = true;

    protected AvertizareMeteo() {
    }

    public AvertizareMeteo(Judet judet, String codCuloare, String fenomen, String mesaj, String sursa,
                           LocalDateTime valabilaDe, LocalDateTime valabilaPana) {
        this.judet = judet;
        this.codCuloare = codCuloare;
        this.fenomen = fenomen;
        this.mesaj = mesaj;
        this.sursa = sursa;
        this.valabilaDe = valabilaDe;
        this.valabilaPana = valabilaPana;
        this.preluataLa = LocalDateTime.now();
        this.activa = true;
    }

    public Long getId() { return id; }
    public Judet getJudet() { return judet; }
    public String getCodCuloare() { return codCuloare; }
    public String getFenomen() { return fenomen; }
    public String getMesaj() { return mesaj; }
    public String getSursa() { return sursa; }
    public LocalDateTime getValabilaDe() { return valabilaDe; }
    public LocalDateTime getValabilaPana() { return valabilaPana; }
    public LocalDateTime getPreluataLa() { return preluataLa; }
    public boolean isActiva() { return activa; }
    public void setActiva(boolean activa) { this.activa = activa; }
}
