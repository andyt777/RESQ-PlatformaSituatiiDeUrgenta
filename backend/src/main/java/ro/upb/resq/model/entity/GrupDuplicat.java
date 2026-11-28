package ro.upb.resq.model.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Un grup de cereri care probabil descriu aceeași situație (propus de ML). */
@Entity
@Table(name = "grup_duplicat")
public class GrupDuplicat {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "data_creare", nullable = false)
    private LocalDateTime dataCreare;

    /** Cererea care rămâne activă după unire. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "cerere_reprezentativa_id")
    private CerereAjutor cerereReprezentativa;

    @OneToMany(mappedBy = "grupDuplicat")
    private List<CerereAjutor> cereri = new ArrayList<>();

    public GrupDuplicat() {
        this.dataCreare = LocalDateTime.now();
    }

    /** Adaugă cererea în grup și actualizează ambele capete ale relației. */
    public void adaugaCerere(CerereAjutor cerere) {
        cereri.add(cerere);
        cerere.setGrupDuplicat(this);
    }

    /** La respingerea grupării, cererile redevin independente. */
    public void elibereazaCereri() {
        cereri.forEach(cerere -> cerere.setGrupDuplicat(null));
        cereri.clear();
    }

    public boolean esteRezolvat() {
        return cerereReprezentativa != null;
    }

    public Long getId() {
        return id;
    }

    public LocalDateTime getDataCreare() {
        return dataCreare;
    }

    public CerereAjutor getCerereReprezentativa() {
        return cerereReprezentativa;
    }

    public void setCerereReprezentativa(CerereAjutor cerereReprezentativa) {
        this.cerereReprezentativa = cerereReprezentativa;
    }

    public List<CerereAjutor> getCereri() {
        return Collections.unmodifiableList(cereri);
    }
}
