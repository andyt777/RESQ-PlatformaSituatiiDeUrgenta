package ro.upb.resq.model.entity;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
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
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import ro.upb.resq.model.enums.Abilitate;
import ro.upb.resq.security.CriptareCampConverter;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

@Entity
@Table(name = "voluntar")
public class Voluntar implements Alocabil {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Blocare optimistă: Hibernate o crește la fiecare UPDATE și refuză actualizările pe date vechi. */
    @Version
    @Column(nullable = false)
    private long versiune;

    @Convert(converter = CriptareCampConverter.class)
    @Column(nullable = false, length = 255)
    private String telefon;

    @Column(nullable = false)
    private boolean disponibil;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "voluntar_abilitate", joinColumns = @JoinColumn(name = "voluntar_id"))
    @Enumerated(EnumType.STRING)
    @Column(name = "abilitate", nullable = false, length = 30)
    private Set<Abilitate> abilitati = EnumSet.noneOf(Abilitate.class);

    @Column(name = "prag_ore_tura", nullable = false)
    private int pragOreTura = 8;

    @Column(name = "prag_misiuni_tura", nullable = false)
    private int pragMisiuniTura = 5;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "utilizator_id", nullable = false, unique = true)
    private Utilizator utilizator;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "judet_id", nullable = false)
    private Judet judet;

    @OneToMany(mappedBy = "voluntar")
    private List<Misiune> misiuni = new ArrayList<>();

    protected Voluntar() {
    }

    public Voluntar(Utilizator utilizator, Judet judet, String telefon, Set<Abilitate> abilitati) {
        this.utilizator = utilizator;
        this.judet = judet;
        this.telefon = telefon;
        this.abilitati = abilitati.isEmpty() ? EnumSet.noneOf(Abilitate.class) : EnumSet.copyOf(abilitati);
        this.disponibil = true;
    }

    public boolean areAbilitatea(Abilitate abilitate) {
        return abilitati.contains(abilitate);
    }

    /** Numărul misiunilor încă în desfășurare (ACTIVA sau IN_LIVRARE). */
    public long numarMisiuniActive() {
        return misiuni.stream().filter(m -> m.getStatus().esteInCurs()).count();
    }

    @Override
    public boolean poateFiAlocat() {
        return disponibil;
    }

    public long getVersiune() {
        return versiune;
    }

    public Long getId() {
        return id;
    }

    public String getTelefon() {
        return telefon;
    }

    public void setTelefon(String telefon) {
        this.telefon = telefon;
    }

    public boolean isDisponibil() {
        return disponibil;
    }

    public void setDisponibil(boolean disponibil) {
        this.disponibil = disponibil;
    }

    public Set<Abilitate> getAbilitati() {
        return Collections.unmodifiableSet(abilitati);
    }

    public void setAbilitati(Set<Abilitate> abilitati) {
        this.abilitati.clear();
        this.abilitati.addAll(abilitati);
    }

    public Utilizator getUtilizator() {
        return utilizator;
    }

    public Judet getJudet() {
        return judet;
    }

    public void setJudet(Judet judet) {
        this.judet = judet;
    }

    public List<Misiune> getMisiuni() {
        return Collections.unmodifiableList(misiuni);
    }

    public int getPragOreTura() {
        return pragOreTura;
    }

    public void setPragOreTura(int pragOreTura) {
        this.pragOreTura = pragOreTura;
    }

    public int getPragMisiuniTura() {
        return pragMisiuniTura;
    }

    public void setPragMisiuniTura(int pragMisiuniTura) {
        this.pragMisiuniTura = pragMisiuniTura;
    }
}
