package ro.upb.resq.model.dto;

import ro.upb.resq.model.entity.Judet;
import ro.upb.resq.model.entity.Utilizator;
import ro.upb.resq.model.entity.Voluntar;
import ro.upb.resq.model.enums.Abilitate;
import ro.upb.resq.model.enums.Rol;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;
import java.util.Set;

/** Un cont, fără parolă. Câmpurile de voluntar sunt null pentru celelalte roluri. */
public class UtilizatorDto implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;
    private String nume;
    private String email;
    private Rol rol;
    private Long voluntarId;
    private String telefon;
    private String judetCod;
    private Set<Abilitate> abilitati;
    private Boolean disponibil;
    private List<String> judeteCoduri;

    public UtilizatorDto() {
    }

    public static UtilizatorDto din(Utilizator utilizator, Voluntar voluntar) {
        UtilizatorDto dto = new UtilizatorDto();
        dto.id = utilizator.getId();
        dto.nume = utilizator.getNume();
        dto.email = utilizator.getEmail();
        dto.rol = utilizator.getRol();
        if (voluntar != null) {
            dto.voluntarId = voluntar.getId();
            dto.telefon = voluntar.getTelefon();
            dto.judetCod = voluntar.getJudet().getCod();
            dto.abilitati = Set.copyOf(voluntar.getAbilitati());
            dto.disponibil = voluntar.isDisponibil();
        }
        dto.judeteCoduri = utilizator.getJudeteAtribuite().stream()
                .map(Judet::getCod)
                .sorted()
                .toList();
        return dto;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getNume() {
        return nume;
    }

    public void setNume(String nume) {
        this.nume = nume;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public Rol getRol() {
        return rol;
    }

    public void setRol(Rol rol) {
        this.rol = rol;
    }

    public Long getVoluntarId() {
        return voluntarId;
    }

    public void setVoluntarId(Long voluntarId) {
        this.voluntarId = voluntarId;
    }

    public String getTelefon() {
        return telefon;
    }

    public void setTelefon(String telefon) {
        this.telefon = telefon;
    }

    public String getJudetCod() {
        return judetCod;
    }

    public void setJudetCod(String judetCod) {
        this.judetCod = judetCod;
    }

    public Set<Abilitate> getAbilitati() {
        return abilitati;
    }

    public void setAbilitati(Set<Abilitate> abilitati) {
        this.abilitati = abilitati;
    }

    public Boolean getDisponibil() {
        return disponibil;
    }

    public void setDisponibil(Boolean disponibil) {
        this.disponibil = disponibil;
    }

    public List<String> getJudeteCoduri() {
        return judeteCoduri;
    }

    public void setJudeteCoduri(List<String> judeteCoduri) {
        this.judeteCoduri = judeteCoduri;
    }
}
