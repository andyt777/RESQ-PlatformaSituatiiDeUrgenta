package ro.upb.resq.model.entity;

import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorColumn;
import jakarta.persistence.DiscriminatorType;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Inheritance;
import jakarta.persistence.InheritanceType;
import jakarta.persistence.Table;
import org.hibernate.annotations.Proxy;

import java.time.LocalDate;

/**
 * Resursă abstractă sigilată (Java 21 sealed). Toate subclasele permise stau în tabela „resursa”
 * (SINGLE_TABLE), diferențiate prin coloana discriminator „tip”.
 * Proxy(lazy = false): tabela conține doar nomenclatorul de bază și permite pattern matching
 * exhaustiv în switch fără subclase proxy generate la rulare.
 */
@Entity
@Proxy(lazy = false)
@SuppressWarnings("deprecation")
@Table(name = "resursa")
@Inheritance(strategy = InheritanceType.SINGLE_TABLE)
@DiscriminatorColumn(name = "tip", discriminatorType = DiscriminatorType.STRING, length = 31)
public abstract sealed class Resursa implements Alocabil permits Apa, Aliment, Medicament, ArticolIgiena {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String nume;

    @Column(name = "unitate_masura", nullable = false, length = 20)
    private String unitateMasura;

    @Column(name = "prag_alerta", nullable = false)
    private int pragAlerta;

    protected Resursa() {
    }

    /** Resursă cu pragul implicit al subclasei (apel polimorfic la pragImplicit()). */
    protected Resursa(String nume, String unitateMasura) {
        this.nume = nume;
        this.unitateMasura = unitateMasura;
        this.pragAlerta = pragImplicit();
    }

    protected Resursa(String nume, String unitateMasura, int pragAlerta) {
        this.nume = nume;
        this.unitateMasura = unitateMasura;
        this.pragAlerta = pragAlerta;
    }

    /** Resursele perisabile au dată de expirare. */
    public abstract boolean estePerisabila();

    /** Pragul de alertă folosit când nu se dă unul explicit; fiecare subclasă îl suprascrie. */
    protected abstract int pragImplicit();

    /** Numele tipului (valoarea discriminatorului), ex. „APA”. */
    public abstract String getTip();

    /** Implicit o resursă se poate aloca; resursele perisabile verifică expirarea. */
    @Override
    public boolean poateFiAlocat() {
        return true;
    }

    /**
     * Data de expirare; null pentru resursele neperisabile. Suprascrisă în Aliment și Medicament.
     * Ca metodă (nu instanceof), funcționează corect și prin proxy-urile lazy ale Hibernate.
     */
    public LocalDate getDataExpirare() {
        return null;
    }

    public boolean esteSubPrag(int cantitate) {
        return cantitate < pragAlerta;
    }

    /**
     * Pattern matching exhaustiv (Java 21) pe ierarhia sigilată Resursa — fără ramură default:
     * compilatorul garantează tratarea tuturor subclaselor permise.
     */
    public static String descrieDepozitare(Resursa resursa) {
        return switch (resursa) {
            case Apa apa -> "Lichid neperisabil (" + apa.getUnitateMasura() + ", prag " + apa.getPragAlerta() + ")";
            case Aliment al -> "Aliment perisabil" + (al.getDataExpirare() != null ? " (exp. " + al.getDataExpirare() + ")" : "");
            case Medicament med -> "Stoc sanitar" + (med.getDataExpirare() != null ? " (exp. " + med.getDataExpirare() + ")" : "");
            case ArticolIgiena ig -> "Articol neperisabil (" + ig.getUnitateMasura() + ")";
        };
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

    public String getUnitateMasura() {
        return unitateMasura;
    }

    public void setUnitateMasura(String unitateMasura) {
        this.unitateMasura = unitateMasura;
    }

    public int getPragAlerta() {
        return pragAlerta;
    }

    public void setPragAlerta(int pragAlerta) {
        this.pragAlerta = pragAlerta;
    }
}
