package ro.upb.resq.model.entity;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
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
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import ro.upb.resq.model.enums.StatusMisiune;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Entity
@Table(name = "misiune")
public class Misiune {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "data_start", nullable = false)
    private LocalDateTime dataStart;

    @Column(name = "data_finalizare")
    private LocalDateTime dataFinalizare;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 15)
    private StatusMisiune status;

    /** Blocată după prea multe coduri de confirmare greșite; o deblochează coordonatorul. */
    @Column(nullable = false)
    private boolean blocata;

    /** Livrare fără contact (ex. epidemie): resursele se lasă la ușă, codul de 6 cifre se transmite prin ușă/telefon. */
    @Column(name = "livrare_fara_contact", nullable = false)
    private boolean livrareFaraContact;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "voluntar_id", nullable = false)
    private Voluntar voluntar;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cerere_id", nullable = false, unique = true)
    private CerereAjutor cerere;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "adapost_id", nullable = false)
    private Adapost adapost;

    /** Ridicările în ordine (1 pentru alocare simplă, până la 2 pentru Plan B împărțit). */
    @OneToMany(mappedBy = "misiune", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("ordine ASC")
    private List<RidicareMisiune> ridicari = new ArrayList<>();

    protected Misiune() {
    }

    public Misiune(Voluntar voluntar, CerereAjutor cerere, Adapost adapost) {
        this.voluntar = voluntar;
        this.cerere = cerere;
        this.adapost = adapost;
        this.status = StatusMisiune.ACTIVA;
        this.dataStart = LocalDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public LocalDateTime getDataStart() {
        return dataStart;
    }

    public LocalDateTime getDataFinalizare() {
        return dataFinalizare;
    }

    public void setDataFinalizare(LocalDateTime dataFinalizare) {
        this.dataFinalizare = dataFinalizare;
    }

    public StatusMisiune getStatus() {
        return status;
    }

    public void setStatus(StatusMisiune status) {
        this.status = status;
    }

    public boolean isBlocata() {
        return blocata;
    }

    public void setBlocata(boolean blocata) {
        this.blocata = blocata;
    }

    public boolean isLivrareFaraContact() {
        return livrareFaraContact;
    }

    public void setLivrareFaraContact(boolean livrareFaraContact) {
        this.livrareFaraContact = livrareFaraContact;
    }

    /** true dacă misiunea aparține voluntarului cu acest cont de utilizator. */
    public boolean apartineUtilizatorului(Long utilizatorId) {
        return voluntar.getUtilizator().getId().equals(utilizatorId);
    }

    public Voluntar getVoluntar() {
        return voluntar;
    }

    public CerereAjutor getCerere() {
        return cerere;
    }

    public Adapost getAdapost() {
        return adapost;
    }

    public List<RidicareMisiune> getRidicari() {
        return Collections.unmodifiableList(ridicari);
    }

    public RidicareMisiune adaugaRidicare(Adapost adapostRidicare, int ordine, double distantaKm) {
        RidicareMisiune ridicare = new RidicareMisiune(this, adapostRidicare, ordine, distantaKm);
        this.ridicari.add(ridicare);
        return ridicare;
    }
}
