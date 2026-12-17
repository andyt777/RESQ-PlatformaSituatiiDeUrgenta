package ro.upb.resq.model.entity;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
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
import ro.upb.resq.model.enums.Abilitate;
import ro.upb.resq.model.enums.StareInscriere;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

/** Cerere publică de înscriere ca voluntar, aprobată sau respinsă de coordonator / admin (Etapa 5). */
@Entity
@Table(name = "inscriere_voluntar")
public class InscriereVoluntar {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String nume;

    @Column(nullable = false, length = 150)
    private String email;

    @Column(nullable = false, length = 15)
    private String telefon;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "judet_id", nullable = false)
    private Judet judet;

    @Column(nullable = false, length = 160)
    private String zona;

    @Column(name = "disponibilitate_text", nullable = false, length = 200)
    private String disponibilitateText;

    @Column(length = 1000)
    private String motivatie;

    @Column(name = "consimtamant_gdpr", nullable = false)
    private boolean consimtamantGdpr;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StareInscriere stare = StareInscriere.IN_ASTEPTARE;

    @Column(name = "motiv_respingere", length = 500)
    private String motivRespingere;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "decisa_de_id")
    private Utilizator decisaDe;

    @Column(name = "creata_la", nullable = false)
    private LocalDateTime creataLa;

    @Column(name = "decisa_la")
    private LocalDateTime decisaLa;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "inscriere_voluntar_abilitate", joinColumns = @JoinColumn(name = "inscriere_id"))
    @Enumerated(EnumType.STRING)
    @Column(name = "abilitate", nullable = false, length = 30)
    private Set<Abilitate> abilitati = EnumSet.noneOf(Abilitate.class);

    protected InscriereVoluntar() {
    }

    public InscriereVoluntar(String nume, String email, String telefon, Judet judet, String zona,
                             String disponibilitateText, String motivatie, boolean consimtamantGdpr,
                             Set<Abilitate> abilitati, LocalDateTime creataLa) {
        this.nume = nume;
        this.email = email;
        this.telefon = telefon;
        this.judet = judet;
        this.zona = zona;
        this.disponibilitateText = disponibilitateText;
        this.motivatie = motivatie;
        this.consimtamantGdpr = consimtamantGdpr;
        this.abilitati = abilitati == null || abilitati.isEmpty()
                ? EnumSet.noneOf(Abilitate.class)
                : EnumSet.copyOf(abilitati);
        this.stare = StareInscriere.IN_ASTEPTARE;
        this.creataLa = creataLa;
    }

    public void aproba(Utilizator decident, LocalDateTime acum) {
        this.stare = StareInscriere.APROBATA;
        this.decisaDe = decident;
        this.decisaLa = acum;
    }

    public void respinge(Utilizator decident, String motiv, LocalDateTime acum) {
        this.stare = StareInscriere.RESPINSA;
        this.motivRespingere = motiv;
        this.decisaDe = decident;
        this.decisaLa = acum;
    }

    public Long getId() {
        return id;
    }

    public String getNume() {
        return nume;
    }

    public String getEmail() {
        return email;
    }

    public String getTelefon() {
        return telefon;
    }

    public Judet getJudet() {
        return judet;
    }

    public String getZona() {
        return zona;
    }

    public String getDisponibilitateText() {
        return disponibilitateText;
    }

    public String getMotivatie() {
        return motivatie;
    }

    public boolean isConsimtamantGdpr() {
        return consimtamantGdpr;
    }

    public StareInscriere getStare() {
        return stare;
    }

    public String getMotivRespingere() {
        return motivRespingere;
    }

    public Utilizator getDecisaDe() {
        return decisaDe;
    }

    public LocalDateTime getCreataLa() {
        return creataLa;
    }

    public LocalDateTime getDecisaLa() {
        return decisaLa;
    }

    public Set<Abilitate> getAbilitati() {
        return Collections.unmodifiableSet(abilitati);
    }
}
