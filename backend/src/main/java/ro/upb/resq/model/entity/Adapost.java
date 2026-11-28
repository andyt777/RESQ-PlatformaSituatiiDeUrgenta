package ro.upb.resq.model.entity;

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
import java.util.List;

@Entity
@Table(name = "adapost")
public class Adapost implements Raportabil {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 150)
    private String nume;

    @Column(nullable = false)
    private String adresa;

    @Column(nullable = false)
    private double latitudine;

    @Column(nullable = false)
    private double longitudine;

    @Column(nullable = false)
    private int capacitate;

    @Column(nullable = false)
    private int ocupare;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "judet_id", nullable = false)
    private Judet judet;

    @OneToMany(mappedBy = "adapost")
    private List<Stoc> stocuri = new ArrayList<>();

    protected Adapost() {
    }

    /** Adăpost nou, gol (ocupare 0). */
    public Adapost(String nume, String adresa, double latitudine, double longitudine,
                   int capacitate, Judet judet) {
        this(nume, adresa, latitudine, longitudine, capacitate, 0, judet);
    }

    /** Adăpost care are deja persoane cazate. */
    public Adapost(String nume, String adresa, double latitudine, double longitudine,
                   int capacitate, int ocupare, Judet judet) {
        this.nume = nume;
        this.adresa = adresa;
        this.latitudine = latitudine;
        this.longitudine = longitudine;
        this.capacitate = capacitate;
        this.ocupare = ocupare;
        this.judet = judet;
    }

    public int locuriLibere() {
        return capacitate - ocupare;
    }

    public boolean estePlin() {
        return ocupare >= capacitate;
    }

    /** Gradul de ocupare între 0 și 1. */
    public double gradOcupare() {
        return capacitate == 0 ? 0 : (double) ocupare / capacitate;
    }

    @Override
    public String etichetaRaport() {
        return nume + " (" + ocupare + "/" + capacitate + ")";
    }

    public Long getId() {
        return id;
    }

    public String getNume() {
        return nume;
    }

    public void setNume(String nume) {
        this.nume = nume;
    }

    public String getAdresa() {
        return adresa;
    }

    public void setAdresa(String adresa) {
        this.adresa = adresa;
    }

    public double getLatitudine() {
        return latitudine;
    }

    public void setLatitudine(double latitudine) {
        this.latitudine = latitudine;
    }

    public double getLongitudine() {
        return longitudine;
    }

    public void setLongitudine(double longitudine) {
        this.longitudine = longitudine;
    }

    public int getCapacitate() {
        return capacitate;
    }

    public void setCapacitate(int capacitate) {
        this.capacitate = capacitate;
    }

    public int getOcupare() {
        return ocupare;
    }

    public void setOcupare(int ocupare) {
        this.ocupare = ocupare;
    }

    @Override
    public Judet getJudet() {
        return judet;
    }

    public void setJudet(Judet judet) {
        this.judet = judet;
    }

    public List<Stoc> getStocuri() {
        return stocuri;
    }
}
