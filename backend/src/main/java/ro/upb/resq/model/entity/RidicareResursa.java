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

/** Resursă și cantitate ridicată de voluntar dintr-un anumit adăpost, în cadrul unei {@link RidicareMisiune}. */
@Entity
@Table(name = "ridicare_resursa")
public class RidicareResursa {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ridicare_id", nullable = false)
    private RidicareMisiune ridicare;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "resursa_id", nullable = false)
    private Resursa resursa;

    @Column(nullable = false)
    private int cantitate;

    protected RidicareResursa() {
    }

    public RidicareResursa(RidicareMisiune ridicare, Resursa resursa, int cantitate) {
        this.ridicare = ridicare;
        this.resursa = resursa;
        this.cantitate = cantitate;
    }

    public Long getId() {
        return id;
    }

    public RidicareMisiune getRidicare() {
        return ridicare;
    }

    public Resursa getResursa() {
        return resursa;
    }

    public int getCantitate() {
        return cantitate;
    }
}
