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
import ro.upb.resq.model.enums.StareRevendicare;

import java.time.LocalDateTime;

/** Revendicarea unei cereri de către o organizație parteneră ONG, cu expirare automată și control al coordonatorului. */
@Entity
@Table(name = "revendicare_cerere")
public class RevendicareCerere {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cerere_id", nullable = false)
    private CerereAjutor cerere;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "organizatie_id", nullable = false)
    private OrganizatiePartener organizatie;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "utilizator_id", nullable = false)
    private Utilizator utilizator;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StareRevendicare stare = StareRevendicare.ACTIVA;

    @Column(name = "revendicata_la", nullable = false)
    private LocalDateTime revendicataLa;

    @Column(name = "expira_la", nullable = false)
    private LocalDateTime expiraLa;

    @Column(name = "motiv_anulare", length = 300)
    private String motivAnulare;

    protected RevendicareCerere() {
    }

    public RevendicareCerere(CerereAjutor cerere, OrganizatiePartener organizatie, Utilizator utilizator,
                             LocalDateTime revendicataLa, LocalDateTime expiraLa) {
        this.cerere = cerere;
        this.organizatie = organizatie;
        this.utilizator = utilizator;
        this.stare = StareRevendicare.ACTIVA;
        this.revendicataLa = revendicataLa;
        this.expiraLa = expiraLa;
    }

    public Long getId() { return id; }
    public CerereAjutor getCerere() { return cerere; }
    public OrganizatiePartener getOrganizatie() { return organizatie; }
    public Utilizator getUtilizator() { return utilizator; }
    public StareRevendicare getStare() { return stare; }
    public void setStare(StareRevendicare stare) { this.stare = stare; }
    public LocalDateTime getRevendicataLa() { return revendicataLa; }
    public LocalDateTime getExpiraLa() { return expiraLa; }
    public String getMotivAnulare() { return motivAnulare; }
    public void setMotivAnulare(String motivAnulare) { this.motivAnulare = motivAnulare; }
}
