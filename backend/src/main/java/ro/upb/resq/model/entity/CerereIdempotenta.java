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

/**
 * Cheie de idempotență pentru POST /api/cereri (IMPLEMENTARE.md — Etapa 1):
 * reține răspunsul primei trimiteri pentru o fereastră limitată (24h), ca o retrimitere
 * (inclusiv din modul offline al cetățeanului) să nu creeze niciodată o a doua cerere.
 */
@Entity
@Table(name = "cerere_idempotenta")
public class CerereIdempotenta {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "cheie_idempotenta", nullable = false, unique = true, length = 128)
    private String cheieIdempotenta;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cerere_id", nullable = false)
    private CerereAjutor cerere;

    @Column(name = "raspuns_json", nullable = false, length = 2000)
    private String raspunsJson;

    @Column(name = "creata_la", nullable = false)
    private LocalDateTime creataLa;

    @Column(name = "expira_la", nullable = false)
    private LocalDateTime expiraLa;

    protected CerereIdempotenta() {
    }

    public CerereIdempotenta(String cheieIdempotenta, CerereAjutor cerere, String raspunsJson,
                             LocalDateTime creataLa, LocalDateTime expiraLa) {
        this.cheieIdempotenta = cheieIdempotenta;
        this.cerere = cerere;
        this.raspunsJson = raspunsJson;
        this.creataLa = creataLa;
        this.expiraLa = expiraLa;
    }

    public boolean esteExpirataLa(LocalDateTime moment) {
        return !expiraLa.isAfter(moment);
    }

    public Long getId() {
        return id;
    }

    public String getCheieIdempotenta() {
        return cheieIdempotenta;
    }

    public CerereAjutor getCerere() {
        return cerere;
    }

    public String getRaspunsJson() {
        return raspunsJson;
    }

    public LocalDateTime getCreataLa() {
        return creataLa;
    }

    public LocalDateTime getExpiraLa() {
        return expiraLa;
    }
}
