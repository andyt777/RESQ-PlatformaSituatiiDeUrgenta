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
import ro.upb.resq.model.enums.TipAlerta;

import java.time.LocalDateTime;

/** Alertă pentru coordonator: despre un stoc (prag, prognoză) sau despre o misiune (blocată). */
@Entity
@Table(name = "alerta")
public class Alerta {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TipAlerta tip;

    @Column(nullable = false, length = 500)
    private String mesaj;

    @Column(nullable = false)
    private LocalDateTime data;

    @Column(nullable = false)
    private boolean citita;

    /** Completat doar la alertele de tip PROGNOZA_EPUIZARE. */
    @Column(name = "zile_ramase")
    private Double zileRamase;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "stoc_id")
    private Stoc stoc;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "misiune_id")
    private Misiune misiune;

    protected Alerta() {
    }

    /** Alertă de prag pentru un stoc (fără prognoză). */
    public Alerta(Stoc stoc, TipAlerta tip, String mesaj) {
        this(stoc, tip, mesaj, null);
    }

    /** Alertă de prognoză, cu zilele rămase estimate de ML. */
    public Alerta(Stoc stoc, TipAlerta tip, String mesaj, Double zileRamase) {
        this.stoc = stoc;
        this.tip = tip;
        this.mesaj = mesaj;
        this.zileRamase = zileRamase;
        this.data = LocalDateTime.now();
        this.citita = false;
    }

    /** Alertă despre o misiune (ex. blocată după coduri greșite). */
    public Alerta(Misiune misiune, TipAlerta tip, String mesaj) {
        this.misiune = misiune;
        this.tip = tip;
        this.mesaj = mesaj;
        this.data = LocalDateTime.now();
        this.citita = false;
    }

    public void marcheazaCitita() {
        this.citita = true;
    }

    public Long getId() {
        return id;
    }

    public TipAlerta getTip() {
        return tip;
    }

    public String getMesaj() {
        return mesaj;
    }

    public LocalDateTime getData() {
        return data;
    }

    public boolean isCitita() {
        return citita;
    }

    public Double getZileRamase() {
        return zileRamase;
    }

    public Stoc getStoc() {
        return stoc;
    }

    public Misiune getMisiune() {
        return misiune;
    }
}
