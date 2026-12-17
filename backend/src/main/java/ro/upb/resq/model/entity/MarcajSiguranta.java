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

/** Marcaj public minimal „Sunt în siguranță” (cutremur / situație de urgență). */
@Entity
@Table(name = "marcaj_siguranta")
public class MarcajSiguranta {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String nume;

    @Column(nullable = false, length = 100)
    private String localitate;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "judet_id", nullable = false)
    private Judet judet;

    @Column(nullable = false, length = 280)
    private String mesaj;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "incident_id")
    private Incident incident;

    @Column(name = "creat_la", nullable = false)
    private LocalDateTime creatLa;

    protected MarcajSiguranta() {
    }

    public MarcajSiguranta(String nume, String localitate, Judet judet, String mesaj, Incident incident) {
        this.nume = nume;
        this.localitate = localitate;
        this.judet = judet;
        this.mesaj = mesaj;
        this.incident = incident;
        this.creatLa = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public String getNume() { return nume; }
    public String getLocalitate() { return localitate; }
    public Judet getJudet() { return judet; }
    public String getMesaj() { return mesaj; }
    public Incident getIncident() { return incident; }
    public LocalDateTime getCreatLa() { return creatLa; }
}
