package ro.upb.resq.model.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import ro.upb.resq.model.enums.NivelUrgenta;
import ro.upb.resq.security.CriptareCampConverter;

import java.time.LocalDateTime;

/**
 * Exemplu etichetat real: nivelul ales de coordonator când diferă de sugestia ML.
 * Cât timp NU a fost folosită la antrenare, o nouă schimbare de nivel pe aceeași cerere
 * actualizează eticheta (o cerere = un singur exemplu). După antrenare devine imuabilă (8.6).
 */
@Entity
@Table(name = "corectura_urgenta")
public class CorecturaUrgenta {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Convert(converter = CriptareCampConverter.class)
    @Column(nullable = false, length = 4000, updatable = false)
    private String descriere;

    @Enumerated(EnumType.STRING)
    @Column(name = "nivel_sugerat", length = 10, updatable = false)
    private NivelUrgenta nivelSugerat;

    @Enumerated(EnumType.STRING)
    @Column(name = "nivel_corectat", nullable = false, length = 10)
    private NivelUrgenta nivelCorectat;

    @Column(nullable = false)
    private LocalDateTime data;

    @Column(name = "folosita_la_antrenare", nullable = false)
    private boolean folositaLaAntrenare;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cerere_id", nullable = false, updatable = false)
    private CerereAjutor cerere;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "utilizator_id", nullable = false)
    private Utilizator utilizator;

    protected CorecturaUrgenta() {
    }

    public CorecturaUrgenta(CerereAjutor cerere, NivelUrgenta nivelSugerat,
                            NivelUrgenta nivelCorectat, Utilizator utilizator) {
        this.cerere = cerere;
        this.descriere = cerere.getDescriere();
        this.nivelSugerat = nivelSugerat;
        this.nivelCorectat = nivelCorectat;
        this.utilizator = utilizator;
        this.data = LocalDateTime.now();
        this.folositaLaAntrenare = false;
    }

    /** Coordonatorul s-a răzgândit înainte de reantrenare: păstrăm ultima lui alegere. */
    public void reeticheteaza(NivelUrgenta nivelCorectatNou, Utilizator autor) {
        if (folositaLaAntrenare) {
            throw new IllegalStateException("Corectura a fost deja folosită la antrenare și nu se mai modifică.");
        }
        this.nivelCorectat = nivelCorectatNou;
        this.utilizator = autor;
        this.data = LocalDateTime.now();
    }

    public void marcheazaFolositaLaAntrenare() {
        this.folositaLaAntrenare = true;
    }

    public Long getId() {
        return id;
    }

    public String getDescriere() {
        return descriere;
    }

    public NivelUrgenta getNivelSugerat() {
        return nivelSugerat;
    }

    public NivelUrgenta getNivelCorectat() {
        return nivelCorectat;
    }

    public LocalDateTime getData() {
        return data;
    }

    public boolean isFolositaLaAntrenare() {
        return folositaLaAntrenare;
    }

    public CerereAjutor getCerere() {
        return cerere;
    }

    public Utilizator getUtilizator() {
        return utilizator;
    }
}
