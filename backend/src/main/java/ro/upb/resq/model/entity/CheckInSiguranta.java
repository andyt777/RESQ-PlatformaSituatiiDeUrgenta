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
import ro.upb.resq.model.enums.StareCheckIn;
import ro.upb.resq.model.enums.TipZonaHarta;

import java.time.LocalDateTime;

/**
 * Check-in de siguranță („Sunt bine”) pornit când un voluntar în livrare intră într-o zonă
 * INUNDATA sau EXCLUDERE. Nu stochează coordonatele GPS ale voluntarului.
 */
@Entity
@Table(name = "check_in_siguranta")
public class CheckInSiguranta {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "misiune_id", nullable = false)
    private Misiune misiune;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "voluntar_id", nullable = false)
    private Voluntar voluntar;

    @Column(name = "zona_nume", nullable = false, length = 160)
    private String zonaNume;

    @Enumerated(EnumType.STRING)
    @Column(name = "tip_zona", nullable = false, length = 20)
    private TipZonaHarta tipZona;

    @Column(name = "pornit_la", nullable = false)
    private LocalDateTime pornitLa;

    @Column(name = "termen_limita", nullable = false)
    private LocalDateTime termenLimita;

    @Column(name = "confirmat_la")
    private LocalDateTime confirmatLa;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StareCheckIn stare = StareCheckIn.ACTIV;

    @Column(name = "alerta_emisa", nullable = false)
    private boolean alertaEmisa;

    protected CheckInSiguranta() {
    }

    public CheckInSiguranta(Misiune misiune, Voluntar voluntar, String zonaNume, TipZonaHarta tipZona,
                            LocalDateTime pornitLa, LocalDateTime termenLimita) {
        this.misiune = misiune;
        this.voluntar = voluntar;
        this.zonaNume = zonaNume;
        this.tipZona = tipZona;
        this.pornitLa = pornitLa;
        this.termenLimita = termenLimita;
        this.stare = StareCheckIn.ACTIV;
        this.alertaEmisa = false;
    }

    public void confirma(LocalDateTime acum) {
        this.stare = StareCheckIn.CONFIRMAT;
        this.confirmatLa = acum;
    }

    public void marcheazaExpirat() {
        this.stare = StareCheckIn.EXPIRAT;
        this.alertaEmisa = true;
    }

    public Long getId() {
        return id;
    }

    public Misiune getMisiune() {
        return misiune;
    }

    public Voluntar getVoluntar() {
        return voluntar;
    }

    public String getZonaNume() {
        return zonaNume;
    }

    public TipZonaHarta getTipZona() {
        return tipZona;
    }

    public LocalDateTime getPornitLa() {
        return pornitLa;
    }

    public LocalDateTime getTermenLimita() {
        return termenLimita;
    }

    public LocalDateTime getConfirmatLa() {
        return confirmatLa;
    }

    public StareCheckIn getStare() {
        return stare;
    }

    public boolean isAlertaEmisa() {
        return alertaEmisa;
    }
}
