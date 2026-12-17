package ro.upb.resq.model.entity;

import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;

/** Centru termic pentru valuri de frig (încălzire) sau caniculă (răcorire). */
@Entity
@DiscriminatorValue("CENTRU_TERMIC")
public final class CentruTermic extends FacilitateCritica {

    @Column(name = "mod_termic", length = 20)
    private String modTermic = "MIXT";

    protected CentruTermic() {
    }

    public CentruTermic(String nume, String adresa, double latitudine, double longitudine,
                        Judet judet, int capacitate, String program, String contact, String modTermic) {
        super(nume, adresa, latitudine, longitudine, judet, capacitate, program, contact);
        this.modTermic = (modTermic == null || modTermic.isBlank()) ? "MIXT" : modTermic.trim().toUpperCase();
    }

    @Override
    public String getTip() {
        return "CENTRU_TERMIC";
    }

    @Override
    public String rezumatSpecific() {
        return "Mod " + modTermic + " (" + getOcupare() + "/" + getCapacitate() + " locuri)";
    }

    public String getModTermic() { return modTermic; }
    public void setModTermic(String modTermic) { this.modTermic = modTermic; }
}
