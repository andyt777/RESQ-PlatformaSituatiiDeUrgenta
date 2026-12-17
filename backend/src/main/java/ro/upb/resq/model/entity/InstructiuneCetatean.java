package ro.upb.resq.model.entity;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import ro.upb.resq.model.enums.CategorieInstructiune;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

/**
 * Instrucțiune oficială verificată (DSU / IGSU), afișată cetățenilor și voluntarilor
 * cuvânt cu cuvânt prin Grivei — LLM-ul nu rescrie și nu inventează aceste texte.
 */
@Entity
@Table(name = "instructiune_cetatean")
public class InstructiuneCetatean {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 60)
    private String cod;

    /** TipIncident (ex. CUTREMUR, INUNDATIE) sau GENERAL. */
    @Column(name = "tip_incident", nullable = false, length = 30)
    private String tipIncident;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private CategorieInstructiune categorie;

    @Column(name = "titlu_ro", nullable = false, length = 200)
    private String titluRo;

    @Column(name = "continut_ro", nullable = false, length = 2000)
    private String continutRo;

    @Column(name = "sursa_oficiala", nullable = false, length = 200)
    private String sursaOficiala;

    @Column(name = "regula_context", length = 60)
    private String regulaContext;

    @Column(nullable = false)
    private int ordine;

    @Column(nullable = false)
    private boolean activ = true;

    @OneToMany(mappedBy = "instructiune", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<TraducereVerificata> traduceri = new ArrayList<>();

    protected InstructiuneCetatean() {
    }

    public InstructiuneCetatean(String cod, String tipIncident, CategorieInstructiune categorie,
                                String titluRo, String continutRo, String sursaOficiala,
                                String regulaContext, int ordine) {
        this.cod = cod;
        this.tipIncident = tipIncident;
        this.categorie = categorie;
        this.titluRo = titluRo;
        this.continutRo = continutRo;
        this.sursaOficiala = sursaOficiala;
        this.regulaContext = regulaContext;
        this.ordine = ordine;
        this.activ = true;
    }

    public TraducereVerificata adaugaTraducere(String limba, String titlu, String continut,
                                               String verificataDe, LocalDateTime verificataLa) {
        TraducereVerificata t = new TraducereVerificata(this, limba, titlu, continut, verificataDe, verificataLa);
        this.traduceri.add(t);
        return t;
    }

    public Optional<TraducereVerificata> traducerePentru(String limba) {
        if (limba == null || limba.isBlank() || "RO".equalsIgnoreCase(limba)) {
            return Optional.empty();
        }
        return traduceri.stream()
                .filter(t -> t.getLimba().equalsIgnoreCase(limba))
                .findFirst();
    }

    public Long getId() {
        return id;
    }

    public String getCod() {
        return cod;
    }

    public String getTipIncident() {
        return tipIncident;
    }

    public CategorieInstructiune getCategorie() {
        return categorie;
    }

    public String getTitluRo() {
        return titluRo;
    }

    public String getContinutRo() {
        return continutRo;
    }

    public String getSursaOficiala() {
        return sursaOficiala;
    }

    public String getRegulaContext() {
        return regulaContext;
    }

    public int getOrdine() {
        return ordine;
    }

    public boolean isActiv() {
        return activ;
    }

    public List<TraducereVerificata> getTraduceri() {
        return Collections.unmodifiableList(traduceri);
    }
}
