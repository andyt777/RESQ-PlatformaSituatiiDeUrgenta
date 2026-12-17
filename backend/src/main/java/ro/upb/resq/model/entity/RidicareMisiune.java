package ro.upb.resq.model.entity;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * O oprire de ridicare a resurselor pentru o misiune (Plan B: o misiune poate avea 1 sau 2 ridicări
 * din adăposturi diferite; voluntarul le parcurge în ordinea {@code ordine}).
 */
@Entity
@Table(name = "ridicare_misiune")
public class RidicareMisiune {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "misiune_id", nullable = false)
    private Misiune misiune;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "adapost_id", nullable = false)
    private Adapost adapost;

    @Column(nullable = false)
    private int ordine;

    @Column(name = "distanta_km", nullable = false)
    private double distantaKm;

    @OneToMany(mappedBy = "ridicare", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<RidicareResursa> resurse = new ArrayList<>();

    protected RidicareMisiune() {
    }

    public RidicareMisiune(Misiune misiune, Adapost adapost, int ordine, double distantaKm) {
        this.misiune = misiune;
        this.adapost = adapost;
        this.ordine = ordine;
        this.distantaKm = distantaKm;
    }

    public void adaugaResursa(Resursa resursa, int cantitate) {
        this.resurse.add(new RidicareResursa(this, resursa, cantitate));
    }

    public Long getId() {
        return id;
    }

    public Misiune getMisiune() {
        return misiune;
    }

    public Adapost getAdapost() {
        return adapost;
    }

    public int getOrdine() {
        return ordine;
    }

    public double getDistantaKm() {
        return distantaKm;
    }

    public List<RidicareResursa> getResurse() {
        return Collections.unmodifiableList(resurse);
    }
}
