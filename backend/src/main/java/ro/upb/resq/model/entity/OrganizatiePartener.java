package ro.upb.resq.model.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/** Organizație parteneră (ONG / ISU / Crucea Roșie) asociată rolului PARTENER. */
@Entity
@Table(name = "organizatie_partener")
public class OrganizatiePartener {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 150)
    private String nume;

    @Column(nullable = false, length = 20)
    private String tip;

    @Column(nullable = false, length = 120)
    private String contact;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "utilizator_id")
    private Utilizator utilizator;

    @Column(nullable = false)
    private boolean activa = true;

    protected OrganizatiePartener() {
    }

    public OrganizatiePartener(String nume, String tip, String contact, Utilizator utilizator) {
        this.nume = nume;
        this.tip = tip;
        this.contact = contact;
        this.utilizator = utilizator;
        this.activa = true;
    }

    public Long getId() { return id; }
    public String getNume() { return nume; }
    public String getTip() { return tip; }
    public String getContact() { return contact; }
    public Utilizator getUtilizator() { return utilizator; }
    public boolean isActiva() { return activa; }
}
