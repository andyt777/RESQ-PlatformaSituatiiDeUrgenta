package ro.upb.resq.model.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/** Vehicul disponibil pentru transport la evacuare (locuri libere, accesibilitate, animale). */
@Entity
@Table(name = "vehicul_evacuare")
public class Vehicul {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 50)
    private String indicativ;

    @Column(name = "tip_vehicul", nullable = false, length = 40)
    private String tipVehicul;

    @Column(name = "sofer_nume", nullable = false, length = 100)
    private String soferNume;

    @Column(name = "sofer_telefon", nullable = false, length = 30)
    private String soferTelefon;

    @Column(name = "locuri_totale", nullable = false)
    private int locuriTotale;

    @Column(name = "locuri_ocupate", nullable = false)
    private int locuriOcupate;

    @Column(name = "accesibil_dizabilitati", nullable = false)
    private boolean accesibilDizabilitati;

    @Column(name = "accepta_animale", nullable = false)
    private boolean acceptaAnimale;

    @Column(nullable = false)
    private boolean disponibil = true;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "judet_id", nullable = false)
    private Judet judet;

    @Column(name = "actualizat_la", nullable = false)
    private LocalDateTime actualizatLa;

    protected Vehicul() {
    }

    public Vehicul(String indicativ, String tipVehicul, String soferNume, String soferTelefon,
                   int locuriTotale, boolean accesibilDizabilitati, boolean acceptaAnimale, Judet judet) {
        this.indicativ = indicativ;
        this.tipVehicul = tipVehicul;
        this.soferNume = soferNume;
        this.soferTelefon = soferTelefon;
        this.locuriTotale = Math.max(1, locuriTotale);
        this.locuriOcupate = 0;
        this.accesibilDizabilitati = accesibilDizabilitati;
        this.acceptaAnimale = acceptaAnimale;
        this.disponibil = true;
        this.judet = judet;
        this.actualizatLa = LocalDateTime.now();
    }

    public int locuriLibere() {
        return Math.max(0, locuriTotale - locuriOcupate);
    }

    public Long getId() { return id; }
    public String getIndicativ() { return indicativ; }
    public String getTipVehicul() { return tipVehicul; }
    public String getSoferNume() { return soferNume; }
    public String getSoferTelefon() { return soferTelefon; }
    public int getLocuriTotale() { return locuriTotale; }
    public int getLocuriOcupate() { return locuriOcupate; }
    public void setLocuriOcupate(int locuriOcupate) {
        this.locuriOcupate = Math.max(0, Math.min(locuriOcupate, locuriTotale));
        this.actualizatLa = LocalDateTime.now();
    }
    public boolean isAccesibilDizabilitati() { return accesibilDizabilitati; }
    public boolean isAcceptaAnimale() { return acceptaAnimale; }
    public boolean isDisponibil() { return disponibil; }
    public void setDisponibil(boolean disponibil) {
        this.disponibil = disponibil;
        this.actualizatLa = LocalDateTime.now();
    }
    public Judet getJudet() { return judet; }
    public LocalDateTime getActualizatLa() { return actualizatLa; }
}
