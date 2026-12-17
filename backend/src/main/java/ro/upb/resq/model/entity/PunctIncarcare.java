package ro.upb.resq.model.entity;

import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;

/** Punct de încărcare telefoane/dispozitive medicale cu alimentare de rezervă. */
@Entity
@DiscriminatorValue("PUNCT_INCARCARE")
public final class PunctIncarcare extends FacilitateCritica {

    @Column(name = "prize_disponibile")
    private int prizeDisponibile;

    @Column(name = "generator_activ")
    private boolean generatorActiv;

    protected PunctIncarcare() {
    }

    public PunctIncarcare(String nume, String adresa, double latitudine, double longitudine,
                          Judet judet, int prizeDisponibile, boolean generatorActiv,
                          String program, String contact) {
        super(nume, adresa, latitudine, longitudine, judet, prizeDisponibile, program, contact);
        this.prizeDisponibile = Math.max(0, prizeDisponibile);
        this.generatorActiv = generatorActiv;
    }

    @Override
    public String getTip() {
        return "PUNCT_INCARCARE";
    }

    @Override
    public String rezumatSpecific() {
        return prizeDisponibile + " prize" + (generatorActiv ? " · generator activ" : "");
    }

    public int getPrizeDisponibile() { return prizeDisponibile; }
    public void setPrizeDisponibile(int prizeDisponibile) {
        this.prizeDisponibile = Math.max(0, prizeDisponibile);
        setCapacitate(this.prizeDisponibile);
    }
    public boolean isGeneratorActiv() { return generatorActiv; }
    public void setGeneratorActiv(boolean generatorActiv) { this.generatorActiv = generatorActiv; }
}
