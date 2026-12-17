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

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.HexFormat;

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

    /** Lanț criptografic SHA-256 pentru detectarea modificărilor neautorizate în baza de date (Etapa 7). */
    @Column(name = "hash_anterior", length = 64, updatable = false)
    private String hashAnterior;

    @Column(name = "hash_curent", length = 64, updatable = false)
    private String hashCurent;

    public static final String HASH_GENESIS = "GENESIS";

    protected JurnalAudit() {
    }

    public JurnalAudit(TipActiune actiune, String entitate, Long entitateId,
                       String detalii, Utilizator utilizator) {
        this(actiune, entitate, entitateId, detalii, utilizator, HASH_GENESIS);
    }

    public JurnalAudit(TipActiune actiune, String entitate, Long entitateId,
                       String detalii, Utilizator utilizator, String hashAnterior) {
        this.actiune = actiune;
        this.entitate = entitate;
        this.entitateId = entitateId;
        this.detalii = detalii;
        this.utilizator = utilizator;
        this.data = LocalDateTime.now().truncatedTo(ChronoUnit.MILLIS);
        this.hashAnterior = (hashAnterior == null || hashAnterior.isBlank()) ? HASH_GENESIS : hashAnterior;
        this.hashCurent = calculeazaHash(this.hashAnterior, actiune, entitate, entitateId,
                detalii, this.data, utilizator == null ? null : utilizator.getId());
    }

    public static String calculeazaHash(String hashAnterior, TipActiune actiune, String entitate,
                                        Long entitateId, String detalii, LocalDateTime data, Long utilizatorId) {
        String payload = (hashAnterior == null ? HASH_GENESIS : hashAnterior)
                + "|" + (actiune == null ? "" : actiune.name())
                + "|" + (entitate == null ? "" : entitate)
                + "|" + (entitateId == null ? "" : entitateId)
                + "|" + (detalii == null ? "" : detalii)
                + "|" + (data == null ? "" : data.truncatedTo(ChronoUnit.MILLIS).format(DateTimeFormatter.ISO_LOCAL_DATE_TIME))
                + "|" + (utilizatorId == null ? "" : utilizatorId);
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(payload.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 indisponibil.", e);
        }
    }

    public String getHashAnterior() {
        return hashAnterior;
    }

    public String getHashCurent() {
        return hashCurent;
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
