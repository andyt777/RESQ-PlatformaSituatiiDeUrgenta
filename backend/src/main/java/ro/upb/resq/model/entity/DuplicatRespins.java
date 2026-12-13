package ro.upb.resq.model.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * O pereche de cereri despre care coordonatorul a decis că NU sunt duplicate (SPEC 8.5).
 * Perechea se păstrează ordonată (cerereAId &lt; cerereBId), deci (5, 9) și (9, 5) sunt același rând.
 */
@Entity
@Table(name = "duplicat_respins")
public class DuplicatRespins {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "cerere_a_id", nullable = false, updatable = false)
    private Long cerereAId;

    @Column(name = "cerere_b_id", nullable = false, updatable = false)
    private Long cerereBId;

    @Column(name = "data_respingere", nullable = false, updatable = false)
    private LocalDateTime dataRespingere;

    protected DuplicatRespins() {
    }

    public DuplicatRespins(Long cerere1, Long cerere2, LocalDateTime dataRespingere) {
        Objects.requireNonNull(cerere1, "cerere1");
        Objects.requireNonNull(cerere2, "cerere2");
        if (cerere1.equals(cerere2)) {
            throw new IllegalArgumentException("O cerere nu formează o pereche cu ea însăși.");
        }
        this.cerereAId = Math.min(cerere1, cerere2);
        this.cerereBId = Math.max(cerere1, cerere2);
        this.dataRespingere = dataRespingere;
    }

    /** Cheia perechii, independentă de ordinea în care se dau cele două id-uri. */
    public static String cheie(Long cerere1, Long cerere2) {
        return Math.min(cerere1, cerere2) + "-" + Math.max(cerere1, cerere2);
    }

    public String cheie() {
        return cheie(cerereAId, cerereBId);
    }

    public Long getId() {
        return id;
    }

    public Long getCerereAId() {
        return cerereAId;
    }

    public Long getCerereBId() {
        return cerereBId;
    }

    public LocalDateTime getDataRespingere() {
        return dataRespingere;
    }
}
