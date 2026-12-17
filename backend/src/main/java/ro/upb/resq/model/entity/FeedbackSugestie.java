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
import ro.upb.resq.model.enums.TipSugestieFeedback;

import java.time.LocalDateTime;

/** Feedback 👍 / 👎 pe sugestiile ML / AI ale platformei (Etapa 4). */
@Entity
@Table(name = "feedback_sugestie")
public class FeedbackSugestie {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(name = "tip_sugestie", nullable = false, length = 30)
    private TipSugestieFeedback tipSugestie;

    @Column(name = "entitate_id")
    private Long entitateId;

    @Column(nullable = false)
    private boolean util;

    @Column(length = 500)
    private String comentariu;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "utilizator_id")
    private Utilizator utilizator;

    @Column(name = "creat_la", nullable = false)
    private LocalDateTime creatLa;

    protected FeedbackSugestie() {
    }

    public FeedbackSugestie(TipSugestieFeedback tipSugestie, Long entitateId, boolean util,
                            String comentariu, Utilizator utilizator, LocalDateTime creatLa) {
        this.tipSugestie = tipSugestie;
        this.entitateId = entitateId;
        this.util = util;
        this.comentariu = comentariu;
        this.utilizator = utilizator;
        this.creatLa = creatLa;
    }

    public Long getId() {
        return id;
    }

    public TipSugestieFeedback getTipSugestie() {
        return tipSugestie;
    }

    public Long getEntitateId() {
        return entitateId;
    }

    public boolean isUtil() {
        return util;
    }

    public String getComentariu() {
        return comentariu;
    }

    public Utilizator getUtilizator() {
        return utilizator;
    }

    public LocalDateTime getCreatLa() {
        return creatLa;
    }
}
