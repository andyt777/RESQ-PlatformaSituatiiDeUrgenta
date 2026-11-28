package ro.upb.resq.model.dto;

import ro.upb.resq.model.entity.Adapost;
import ro.upb.resq.model.entity.Voluntar;
import ro.upb.resq.model.enums.Abilitate;

import java.io.Serial;
import java.io.Serializable;
import java.util.Set;

/** Propunerea sistemului pentru o cerere. Nu se salvează nimic până la confirmare. */
public class PropunereAlocareDto implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long cerereId;
    private Long adapostId;
    private String adapostNume;
    private String adapostAdresa;
    private double distantaKm;
    private Long voluntarId;
    private String voluntarNume;
    private String voluntarTelefon;
    private Set<Abilitate> voluntarAbilitati;

    public PropunereAlocareDto() {
    }

    public static PropunereAlocareDto din(Long cerereId, Adapost adapost, double distantaKm, Voluntar voluntar) {
        PropunereAlocareDto dto = new PropunereAlocareDto();
        dto.cerereId = cerereId;
        dto.adapostId = adapost.getId();
        dto.adapostNume = adapost.getNume();
        dto.adapostAdresa = adapost.getAdresa();
        dto.distantaKm = Math.round(distantaKm * 100) / 100.0;
        dto.voluntarId = voluntar.getId();
        dto.voluntarNume = voluntar.getUtilizator().getNume();
        dto.voluntarTelefon = voluntar.getTelefon();
        dto.voluntarAbilitati = Set.copyOf(voluntar.getAbilitati()); // copie, nu colecția Hibernate
        return dto;
    }

    public Long getCerereId() {
        return cerereId;
    }

    public void setCerereId(Long cerereId) {
        this.cerereId = cerereId;
    }

    public Long getAdapostId() {
        return adapostId;
    }

    public void setAdapostId(Long adapostId) {
        this.adapostId = adapostId;
    }

    public String getAdapostNume() {
        return adapostNume;
    }

    public void setAdapostNume(String adapostNume) {
        this.adapostNume = adapostNume;
    }

    public String getAdapostAdresa() {
        return adapostAdresa;
    }

    public void setAdapostAdresa(String adapostAdresa) {
        this.adapostAdresa = adapostAdresa;
    }

    public double getDistantaKm() {
        return distantaKm;
    }

    public void setDistantaKm(double distantaKm) {
        this.distantaKm = distantaKm;
    }

    public Long getVoluntarId() {
        return voluntarId;
    }

    public void setVoluntarId(Long voluntarId) {
        this.voluntarId = voluntarId;
    }

    public String getVoluntarNume() {
        return voluntarNume;
    }

    public void setVoluntarNume(String voluntarNume) {
        this.voluntarNume = voluntarNume;
    }

    public String getVoluntarTelefon() {
        return voluntarTelefon;
    }

    public void setVoluntarTelefon(String voluntarTelefon) {
        this.voluntarTelefon = voluntarTelefon;
    }

    public Set<Abilitate> getVoluntarAbilitati() {
        return voluntarAbilitati;
    }

    public void setVoluntarAbilitati(Set<Abilitate> voluntarAbilitati) {
        this.voluntarAbilitati = voluntarAbilitati;
    }
}
