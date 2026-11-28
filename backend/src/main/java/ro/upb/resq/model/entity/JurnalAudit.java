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
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.Immutable;
import ro.upb.resq.model.enums.TipActiune;

import java.time.LocalDateTime;

/**
 * Intrare în jurnalul de audit. Imutabilă: fără setteri, iar @Immutable face
 * ca Hibernate să ignore orice modificare după inserare.
 */
@Entity
@Immutable
@Table(name = "jurnal_audit")
public class JurnalAudit {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30, updatable = false)
    private TipActiune actiune;

    @Column(nullable = false, length = 50, updatable = false)
    private String entitate;

    @Column(name = "entitate_id", updatable = false)
    private Long entitateId;

    /** Detalii în format JSON (ex. valorile înainte și după). */
    @Column(length = 4000, updatable = false)
    private String detalii;

    @Column(nullable = false, updatable = false)
    private LocalDateTime data;

    /** Poate fi null pentru acțiuni de sistem (ex. joburi programate). */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "utilizator_id", updatable = false)
    private Utilizator utilizator;

    protected JurnalAudit() {
    }

    public JurnalAudit(TipActiune actiune, String entitate, Long entitateId,
                       String detalii, Utilizator utilizator) {
        this.actiune = actiune;
        this.entitate = entitate;
        this.entitateId = entitateId;
        this.detalii = detalii;
        this.utilizator = utilizator;
        this.data = LocalDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public TipActiune getActiune() {
        return actiune;
    }

    public String getEntitate() {
        return entitate;
    }

    public Long getEntitateId() {
        return entitateId;
    }

    public String getDetalii() {
        return detalii;
    }

    public LocalDateTime getData() {
        return data;
    }

    public Utilizator getUtilizator() {
        return utilizator;
    }
}
