package ro.upb.resq.model.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.springframework.security.crypto.password.PasswordEncoder;
import ro.upb.resq.model.enums.Rol;

@Entity
@Table(name = "utilizator")
public class Utilizator {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String nume;

    @Column(nullable = false, unique = true, length = 150)
    private String email;

    /** Hash-ul BCrypt. Intenționat fără getter public: nu iese niciodată din entitate. */
    @Column(name = "parola_criptata", nullable = false, length = 100)
    private String parolaCriptata;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Rol rol;

    protected Utilizator() {
        // cerut de JPA
    }

    public Utilizator(String nume, String email, String parolaCriptata, Rol rol) {
        this.nume = nume;
        this.email = email;
        this.parolaCriptata = parolaCriptata;
        this.rol = rol;
    }

    /** Verifică parola fără să expună hash-ul în afara entității. */
    public boolean verificaParola(String parolaBruta, PasswordEncoder encoder) {
        return encoder.matches(parolaBruta, parolaCriptata);
    }

    public void schimbaParola(String parolaBruta, PasswordEncoder encoder) {
        this.parolaCriptata = encoder.encode(parolaBruta);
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
