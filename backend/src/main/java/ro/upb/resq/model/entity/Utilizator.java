package ro.upb.resq.model.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.Table;
import org.springframework.security.crypto.password.PasswordEncoder;
import ro.upb.resq.model.enums.Rol;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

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

    /** Intră în JWT; dacă diferă de valoarea din bază, tokenul e respins. */
    @Column(name = "versiune_token", nullable = false)
    private int versiuneToken;

    /**
     * Județele atribuite unui coordonator (implicit închis: fără județe atribuite,
     * coordonatorul nu vede niciun județ; ADMIN are acces global).
     */
    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(
            name = "utilizator_judet",
            joinColumns = @JoinColumn(name = "utilizator_id"),
            inverseJoinColumns = @JoinColumn(name = "judet_id")
    )
    private Set<Judet> judeteAtribuite = new LinkedHashSet<>();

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

    /** Noua parolă invalidează și tokenurile emise cu cea veche. */
    public void schimbaParola(String parolaBruta, PasswordEncoder encoder) {
        this.parolaCriptata = encoder.encode(parolaBruta);
        invalideazaTokenurile();
    }

    /** Toate tokenurile JWT emise până acum pentru acest cont devin invalide. */
    public void invalideazaTokenurile() {
        versiuneToken++;
    }

    public int getVersiuneToken() {
        return versiuneToken;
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

    /** Un rol nou invalidează tokenurile emise cu rolul vechi. */
    public void setRol(Rol rol) {
        if (this.rol != null && this.rol != rol) {
            invalideazaTokenurile();
        }
        this.rol = rol;
    }

    public Set<Judet> getJudeteAtribuite() {
        return Collections.unmodifiableSet(judeteAtribuite);
    }

    public void inlocuiesteJudete(Set<Judet> judeteNoi) {
        this.judeteAtribuite.clear();
        if (judeteNoi != null) {
            this.judeteAtribuite.addAll(judeteNoi);
        }
    }

    public void adaugaJudet(Judet judet) {
        if (judet != null) {
            this.judeteAtribuite.add(judet);
        }
    }
}
