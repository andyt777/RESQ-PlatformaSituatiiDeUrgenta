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
import ro.upb.resq.model.enums.CanalNotificareTip;
import ro.upb.resq.model.enums.StareNotificare;

import java.time.LocalDateTime;

/**
 * Înregistrare Transactional Outbox pentru notificări (Web Push / Email / SMS):
 * se scrie în aceeași tranzacție cu acțiunea (ex. alocare) și este livrată asincron de worker.
 */
@Entity
@Table(name = "notificare_outbox")
public class NotificareOutbox {

    public static final int MAX_INCERCARI = 3;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "destinatar_id", nullable = false)
    private Utilizator destinatar;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 15)
    private CanalNotificareTip canal;

    @Column(name = "adresa_destinatar", nullable = false, length = 300)
    private String adresaDestinatar;

    @Column(nullable = false, length = 200)
    private String titlu;

    @Column(nullable = false, length = 1000)
    private String mesaj;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StareNotificare stare = StareNotificare.IN_ASTEPTARE;

    @Column(nullable = false)
    private int incercari;

    @Column(name = "urmatoarea_incercare", nullable = false)
    private LocalDateTime urmatoareaIncercare;

    @Column(name = "ultima_eroare", length = 300)
    private String ultimaEroare;

    @Column(name = "creata_la", nullable = false)
    private LocalDateTime creataLa;

    @Column(name = "trimisa_la")
    private LocalDateTime trimisaLa;

    protected NotificareOutbox() {
    }

    public NotificareOutbox(Utilizator destinatar, CanalNotificareTip canal, String adresaDestinatar,
                            String titlu, String mesaj, LocalDateTime creataLa) {
        this.destinatar = destinatar;
        this.canal = canal;
        this.adresaDestinatar = adresaDestinatar;
        this.titlu = titlu;
        this.mesaj = mesaj;
        this.stare = StareNotificare.IN_ASTEPTARE;
        this.incercari = 0;
        this.creataLa = creataLa;
        this.urmatoareaIncercare = creataLa;
    }

    public void marcheazaTrimisa(LocalDateTime acum) {
        this.incercari++;
        this.stare = StareNotificare.TRIMISA;
        this.trimisaLa = acum;
        this.ultimaEroare = null;
    }

    public void inregistreazaEsec(String eroare, LocalDateTime acum) {
        this.incercari++;
        this.ultimaEroare = eroare == null ? "Eroare livrare" : eroare.substring(0, Math.min(280, eroare.length()));
        if (this.incercari >= MAX_INCERCARI) {
            this.stare = StareNotificare.ESUATA;
        } else {
            this.urmatoareaIncercare = acum.plusMinutes((long) Math.pow(2, this.incercari));
        }
    }

    public Long getId() {
        return id;
    }

    public Utilizator getDestinatar() {
        return destinatar;
    }

    public CanalNotificareTip getCanal() {
        return canal;
    }

    public String getAdresaDestinatar() {
        return adresaDestinatar;
    }

    public String getTitlu() {
        return titlu;
    }

    public String getMesaj() {
        return mesaj;
    }

    public StareNotificare getStare() {
        return stare;
    }

    public int getIncercari() {
        return incercari;
    }

    public LocalDateTime getUrmatoareaIncercare() {
        return urmatoareaIncercare;
    }

    public String getUltimaEroare() {
        return ultimaEroare;
    }

    public LocalDateTime getCreataLa() {
        return creataLa;
    }

    public LocalDateTime getTrimisaLa() {
        return trimisaLa;
    }
}
