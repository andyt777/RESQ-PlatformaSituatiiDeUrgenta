package ro.upb.resq.model.entity;

import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;

/** Spital: capacitate declarată (paturi + ATI) și stare; fără date despre pacienți. */
@Entity
@DiscriminatorValue("SPITAL")
public final class Spital extends FacilitateCritica {

    @Column(name = "paturi_totale")
    private int paturiTotale;

    @Column(name = "paturi_libere")
    private int paturiLibere;

    @Column(name = "paturi_ati_totale")
    private int paturiAtiTotale;

    @Column(name = "paturi_ati_libere")
    private int paturiAtiLibere;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "responsabil_id")
    private Utilizator responsabil;

    protected Spital() {
    }

    public Spital(String nume, String adresa, double latitudine, double longitudine,
                  Judet judet, int paturiTotale, int paturiLibere,
                  int paturiAtiTotale, int paturiAtiLibere, String contact, Utilizator responsabil) {
        super(nume, adresa, latitudine, longitudine, judet, paturiTotale, "Non-stop (24/7)", contact);
        this.paturiTotale = Math.max(0, paturiTotale);
        this.paturiLibere = Math.max(0, Math.min(paturiLibere, this.paturiTotale));
        this.paturiAtiTotale = Math.max(0, paturiAtiTotale);
        this.paturiAtiLibere = Math.max(0, Math.min(paturiAtiLibere, this.paturiAtiTotale));
        this.responsabil = responsabil;
        setOcupare(this.paturiTotale - this.paturiLibere);
    }

    @Override
    public String getTip() {
        return "SPITAL";
    }

    @Override
    public String rezumatSpecific() {
        return paturiLibere + "/" + paturiTotale + " paturi libere, ATI: "
                + paturiAtiLibere + "/" + paturiAtiTotale;
    }

    public int getPaturiTotale() { return paturiTotale; }
    public void setPaturiTotale(int paturiTotale) {
        this.paturiTotale = Math.max(0, paturiTotale);
        setCapacitate(this.paturiTotale);
    }
    public int getPaturiLibere() { return paturiLibere; }
    public void setPaturiLibere(int paturiLibere) {
        this.paturiLibere = Math.max(0, Math.min(paturiLibere, this.paturiTotale));
        setOcupare(Math.max(0, this.paturiTotale - this.paturiLibere));
    }
    public int getPaturiAtiTotale() { return paturiAtiTotale; }
    public void setPaturiAtiTotale(int paturiAtiTotale) { this.paturiAtiTotale = Math.max(0, paturiAtiTotale); }
    public int getPaturiAtiLibere() { return paturiAtiLibere; }
    public void setPaturiAtiLibere(int paturiAtiLibere) {
        this.paturiAtiLibere = Math.max(0, Math.min(paturiAtiLibere, this.paturiAtiTotale));
    }
    public Utilizator getResponsabil() { return responsabil; }
    public void setResponsabil(Utilizator responsabil) { this.responsabil = responsabil; }
}
