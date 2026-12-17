package ro.upb.resq.model.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/**
 * Raport post-incident („lecții învățate”), completat la închiderea unui incident.
 * Se anonimizează înainte de indexare și respectă retenția de 90 de zile și izolarea pe județ.
 */
@Entity
@Table(name = "raport_post_incident")
public class RaportPostIncident {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "incident_id", nullable = false, unique = true)
    private Incident incident;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "judet_id", nullable = false)
    private Judet judet;

    @Column(name = "ce_a_mers", nullable = false, length = 2000)
    private String ceAMers;

    @Column(name = "ce_nu_a_mers", nullable = false, length = 2000)
    private String ceNuAMers;

    @Column(name = "ce_schimbam", nullable = false, length = 2000)
    private String ceSchimbam;

    @Column(name = "text_anonimizat", nullable = false, length = 4000)
    private String textAnonimizat;

    @Column(name = "vector_json", nullable = false, columnDefinition = "TEXT")
    private String vectorJson;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "creat_de_id")
    private Utilizator creatDe;

    @Column(name = "creat_la", nullable = false)
    private LocalDateTime creatLa;

    @Column(name = "expira_la", nullable = false)
    private LocalDateTime expiraLa;

    protected RaportPostIncident() {
    }

    public RaportPostIncident(Incident incident, Judet judet, String ceAMers, String ceNuAMers,
                              String ceSchimbam, String textAnonimizat, String vectorJson,
                              Utilizator creatDe, LocalDateTime creatLa, LocalDateTime expiraLa) {
        this.incident = incident;
        this.judet = judet;
        this.ceAMers = ceAMers;
        this.ceNuAMers = ceNuAMers;
        this.ceSchimbam = ceSchimbam;
        this.textAnonimizat = textAnonimizat;
        this.vectorJson = vectorJson;
        this.creatDe = creatDe;
        this.creatLa = creatLa;
        this.expiraLa = expiraLa;
    }

    public void actualizeaza(String ceAMers, String ceNuAMers, String ceSchimbam,
                             String textAnonimizat, String vectorJson, LocalDateTime expiraLa) {
        this.ceAMers = ceAMers;
        this.ceNuAMers = ceNuAMers;
        this.ceSchimbam = ceSchimbam;
        this.textAnonimizat = textAnonimizat;
        this.vectorJson = vectorJson;
        this.expiraLa = expiraLa;
    }

    public Long getId() {
        return id;
    }

    public Incident getIncident() {
        return incident;
    }

    public Judet getJudet() {
        return judet;
    }

    public String getCeAMers() {
        return ceAMers;
    }

    public String getCeNuAMers() {
        return ceNuAMers;
    }

    public String getCeSchimbam() {
        return ceSchimbam;
    }

    public String getTextAnonimizat() {
        return textAnonimizat;
    }

    public String getVectorJson() {
        return vectorJson;
    }

    public Utilizator getCreatDe() {
        return creatDe;
    }

    public LocalDateTime getCreatLa() {
        return creatLa;
    }

    public LocalDateTime getExpiraLa() {
        return expiraLa;
    }
}
