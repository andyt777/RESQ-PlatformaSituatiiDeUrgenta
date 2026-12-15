package ro.upb.resq.model.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import ro.upb.resq.config.Validari;
import ro.upb.resq.model.enums.Abilitate;
import ro.upb.resq.model.enums.Rol;

import java.io.Serial;
import java.io.Serializable;
import java.util.HashSet;
import java.util.Set;

import static ro.upb.resq.config.Validari.curata;

/**
 * Crearea sau editarea unui cont de către ADMIN. Pentru rolul VOLUNTAR sunt necesare
 * și telefonul, județul și abilitățile (verificate în service, pentru că depind de rol).
 * La editare, parola lipsă înseamnă „rămâne neschimbată”.
 */
public class UtilizatorRequest implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @NotBlank(message = "numele este obligatoriu")
    @Size(max = 100, message = "numele are cel mult 100 de caractere")
    private String nume;

    @NotBlank(message = "emailul este obligatoriu")
    @Email(message = "emailul nu este valid")
    @Pattern(regexp = Validari.EMAIL, message = "emailul nu este valid")
    @Size(max = 150, message = "emailul are cel mult 150 de caractere")
    private String email;

    /** BCrypt folosește doar primii 72 de octeți, de aici limita maximă. */
    @Size(min = 8, max = 72, message = "parola are între 8 și 72 de caractere")
    private String parola;

    @NotNull(message = "rolul este obligatoriu")
    private Rol rol;

    @Pattern(regexp = Validari.TELEFON_RO, message = "telefonul trebuie să fie un mobil românesc (07xxxxxxxx sau +407xxxxxxxx)")
    private String telefon;

    private String judetCod;

    private Set<Abilitate> abilitati = new HashSet<>();

    /** Codurile județelor atribuite unui COORDONATOR (opțional pentru celelalte roluri). */
    private Set<String> judeteCoduri = new HashSet<>();

    public UtilizatorRequest() {
    }

    public String getNume() {
        return nume;
    }

    public void setNume(String nume) {
        this.nume = curata(nume);
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = curata(email);
    }

    public String getParola() {
        return parola;
    }

    public void setParola(String parola) {
        this.parola = parola;
    }

    public Rol getRol() {
        return rol;
    }

    public void setRol(Rol rol) {
        this.rol = rol;
    }

    public String getTelefon() {
        return telefon;
    }

    public void setTelefon(String telefon) {
        this.telefon = curata(telefon);
    }

    public String getJudetCod() {
        return judetCod;
    }

    public void setJudetCod(String judetCod) {
        this.judetCod = curata(judetCod);
    }

    public Set<Abilitate> getAbilitati() {
        return abilitati;
    }

    public void setAbilitati(Set<Abilitate> abilitati) {
        this.abilitati = abilitati == null ? new HashSet<>() : abilitati;
    }

    public Set<String> getJudeteCoduri() {
        return judeteCoduri;
    }

    public void setJudeteCoduri(Set<String> judeteCoduri) {
        this.judeteCoduri = judeteCoduri == null ? new HashSet<>() : judeteCoduri;
    }
}
