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
import jakarta.persistence.UniqueConstraint;
import org.hibernate.annotations.Immutable;
import ro.upb.resq.model.enums.TipActiuneOffline;

import java.time.LocalDateTime;

/**
 * Evidența acțiunilor offline deja procesate, pentru idempotență la retrimiteri (SPEC 7.3).
 * Cheia unică (voluntar, codActiune) garantează că un voluntar nu poate interfera cu codurile altuia.
 */
@Entity
@Immutable
@Table(name = "actiune_offline",
        uniqueConstraints = @UniqueConstraint(name = "uk_actiune_offline_voluntar_cod",
                columnNames = {"voluntar_id", "cod_actiune"}))
public class ActiuneOffline {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "cod_actiune", nullable = false, updatable = false, length = 64)
    private String codActiune;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "voluntar_id", nullable = false, updatable = false)
    private Voluntar voluntar;

    @Column(name = "misiune_id", nullable = false, updatable = false)
    private Long misiuneId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 20)
    private TipActiuneOffline tip;

    @Column(nullable = false, updatable = false)
    private boolean succes;

    @Column(updatable = false, length = 500)
    private String mesaj;

    @Column(name = "moment_client", updatable = false)
    private LocalDateTime momentClient;

    @Column(name = "procesata_la", nullable = false, updatable = false)
    private LocalDateTime procesataLa;

    protected ActiuneOffline() {
    }

    public ActiuneOffline(String codActiune, Voluntar voluntar, Long misiuneId, TipActiuneOffline tip,
                          boolean succes, String mesaj, LocalDateTime momentClient, LocalDateTime procesataLa) {
        this.codActiune = codActiune;
        this.voluntar = voluntar;
        this.misiuneId = misiuneId;
        this.tip = tip;
        this.succes = succes;
        this.mesaj = mesaj;
        this.momentClient = momentClient;
        this.procesataLa = procesataLa;
    }

    public Long getId() {
        return id;
    }

    public String getCodActiune() {
        return codActiune;
    }

    public Voluntar getVoluntar() {
        return voluntar;
    }

    public Long getMisiuneId() {
        return misiuneId;
    }

    public TipActiuneOffline getTip() {
        return tip;
    }

    public boolean isSucces() {
        return succes;
    }

    public String getMesaj() {
        return mesaj;
    }

    public LocalDateTime getMomentClient() {
        return momentClient;
    }

    public LocalDateTime getProcesataLa() {
        return procesataLa;
    }
}
