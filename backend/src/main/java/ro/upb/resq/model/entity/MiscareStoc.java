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
import ro.upb.resq.model.enums.TipMiscare;

import java.time.LocalDateTime;

/** O intrare (donație) sau o ieșire (distribuire) dintr-un stoc. */
@Entity
@Table(name = "miscare_stoc")
public class MiscareStoc implements Raportabil {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private TipMiscare tip;

    @Column(nullable = false)
    private int cantitate;

    @Column(nullable = false)
    private LocalDateTime data;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "responsabil_id", nullable = false)
    private Utilizator responsabil;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "stoc_id", nullable = false)
    private Stoc stoc;

    protected MiscareStoc() {
    }

    public MiscareStoc(Stoc stoc, TipMiscare tip, int cantitate, Utilizator responsabil) {
        this.stoc = stoc;
        this.tip = tip;
        this.cantitate = cantitate;
        this.responsabil = responsabil;
        this.data = LocalDateTime.now();
    }

    @Override
    public String etichetaRaport() {
        return tip + " " + cantitate + " " + stoc.getResursa().getUnitateMasura()
                + " " + stoc.getResursa().getNume();
    }

    @Override
    public Judet getJudet() {
        return stoc.getAdapost().getJudet();
    }

    public Long getId() {
        return id;
    }

    public TipMiscare getTip() {
        return tip;
    }

    public int getCantitate() {
        return cantitate;
    }

    public LocalDateTime getData() {
        return data;
    }

    public Utilizator getResponsabil() {
        return responsabil;
    }

    public Stoc getStoc() {
        return stoc;
    }
}
