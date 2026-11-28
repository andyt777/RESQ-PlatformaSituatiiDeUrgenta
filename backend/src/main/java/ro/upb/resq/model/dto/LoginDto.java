package ro.upb.resq.model.dto;

import ro.upb.resq.model.enums.Rol;

import java.io.Serial;
import java.io.Serializable;
import java.time.Instant;

/** Răspunsul la login: tokenul JWT și datele de afișat în interfață. */
public class LoginDto implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private String token;
    private String tip = "Bearer";
    private Instant expiraLa;
    private Long id;
    private String nume;
    private String email;
    private Rol rol;

    public LoginDto() {
    }

    public LoginDto(String token, Instant expiraLa, Long id, String nume, String email, Rol rol) {
        this.token = token;
        this.expiraLa = expiraLa;
        this.id = id;
        this.nume = nume;
        this.email = email;
        this.rol = rol;
    }

    public String getToken() {
        return token;
    }

    public void setToken(String token) {
        this.token = token;
    }

    public String getTip() {
        return tip;
    }

    public void setTip(String tip) {
        this.tip = tip;
    }

    public Instant getExpiraLa() {
        return expiraLa;
    }

    public void setExpiraLa(Instant expiraLa) {
        this.expiraLa = expiraLa;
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
}
