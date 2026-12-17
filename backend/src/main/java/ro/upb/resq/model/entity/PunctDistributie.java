package ro.upb.resq.model.entity;

import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;

/** Punct de distribuție apă, alimente sau kituri de urgență. */
@Entity
@DiscriminatorValue("PUNCT_DISTRIBUTIE")
public final class PunctDistributie extends FacilitateCritica {

    @Column(name = "resurse_disponibile", length = 255)
    private String resurseDisponibile;

    protected PunctDistributie() {
    }

    public PunctDistributie(String nume, String adresa, double latitudine, double longitudine,
                            Judet judet, int capacitate, String program, String contact, String resurseDisponibile) {
        super(nume, adresa, latitudine, longitudine, judet, capacitate, program, contact);
        this.resurseDisponibile = resurseDisponibile;
    }

    @Override
    public String getTip() {
        return "PUNCT_DISTRIBUTIE";
    }

    @Override
    public String rezumatSpecific() {
        return resurseDisponibile == null || resurseDisponibile.isBlank()
                ? "Apă potabilă și pachete de bază" : resurseDisponibile;
    }

    public String getResurseDisponibile() { return resurseDisponibile; }
    public void setResurseDisponibile(String resurseDisponibile) { this.resurseDisponibile = resurseDisponibile; }
}
