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

/**
 * Localitate din județele gestionate, folosită pentru detectarea „Zonelor tăcute”
 * (localități din interiorul unui incident fără niciun semnal de la cetățeni).
 */
@Entity
@Table(name = "localitate")
public class Localitate {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "judet_id", nullable = false)
    private Judet judet;

    @Column(nullable = false, length = 120)
    private String nume;

    @Column(nullable = false)
    private double latitudine;

    @Column(nullable = false)
    private double longitudine;

    @Column(nullable = false)
    private int populatie;

    protected Localitate() {
    }

    public Localitate(Judet judet, String nume, double latitudine, double longitudine, int populatie) {
        this.judet = judet;
        this.nume = nume;
        this.latitudine = latitudine;
        this.longitudine = longitudine;
        this.populatie = populatie;
    }

    public Long getId() {
        return id;
    }

    public Judet getJudet() {
        return judet;
    }

    public String getNume() {
        return nume;
    }

    public double getLatitudine() {
        return latitudine;
    }

    public double getLongitudine() {
        return longitudine;
    }

    public int getPopulatie() {
        return populatie;
    }
}
