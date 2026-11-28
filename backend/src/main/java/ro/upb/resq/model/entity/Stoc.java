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
import jakarta.persistence.Version;
import jakarta.persistence.UniqueConstraint;

import java.time.LocalDateTime;

/** Cantitatea unei resurse într-un adăpost. Unic pe (adăpost, resursă). */
@Entity
@Table(name = "stoc", uniqueConstraints = @UniqueConstraint(
        name = "uk_stoc_adapost_resursa", columnNames = {"adapost_id", "resursa_id"}))
public class Stoc {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Blocare optimistă: Hibernate o crește la fiecare UPDATE și refuză actualizările pe date vechi. */
    @Version
    @Column(nullable = false)
    private long versiune;

    @Column(nullable = false)
    private int cantitate;

    @Column(name = "data_actualizare", nullable = false)
    private LocalDateTime dataActualizare;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "adapost_id", nullable = false)
    private Adapost adapost;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "resursa_id", nullable = false)
    private Resursa resursa;

    protected Stoc() {
    }

    public Stoc(Adapost adapost, Resursa resursa, int cantitate) {
        this.adapost = adapost;
        this.resursa = resursa;
        this.cantitate = cantitate;
        this.dataActualizare = LocalDateTime.now();
    }

    public boolean acopera(int cantitateCeruta) {
        return cantitate >= cantitateCeruta;
    }

    /** Polimorfic: pragul vine de la subclasa concretă de Resursa. */
    public boolean esteSubPrag() {
        return resursa.esteSubPrag(cantitate);
    }

    public long getVersiune() {
        return versiune;
    }

    public Long getId() {
        return id;
    }

    public int getCantitate() {
        return cantitate;
    }

    /** Orice schimbare de cantitate actualizează și data. */
    public void setCantitate(int cantitate) {
        this.cantitate = cantitate;
        this.dataActualizare = LocalDateTime.now();
    }

    public LocalDateTime getDataActualizare() {
        return dataActualizare;
    }

    public Adapost getAdapost() {
        return adapost;
    }

    public Resursa getResursa() {
        return resursa;
    }
}
