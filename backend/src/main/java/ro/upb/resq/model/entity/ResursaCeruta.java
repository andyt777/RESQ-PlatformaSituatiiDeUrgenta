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

/** Leagă o cerere de o resursă de care are nevoie, cu cantitatea cerută. */
@Entity
@Table(name = "resursa_ceruta")
public class ResursaCeruta {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private int cantitate;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cerere_id", nullable = false)
    private CerereAjutor cerere;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "resursa_id", nullable = false)
    private Resursa resursa;

    protected ResursaCeruta() {
    }

    /** Se creează prin CerereAjutor.adaugaResursaCeruta, ca relația să rămână consistentă. */
    ResursaCeruta(CerereAjutor cerere, Resursa resursa, int cantitate) {
        this.cerere = cerere;
        this.resursa = resursa;
        this.cantitate = cantitate;
    }

    public Long getId() {
        return id;
    }

    public int getCantitate() {
        return cantitate;
    }

    public void setCantitate(int cantitate) {
        this.cantitate = cantitate;
    }

    public CerereAjutor getCerere() {
        return cerere;
    }

    public Resursa getResursa() {
        return resursa;
    }
}
