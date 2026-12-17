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

import java.time.LocalDateTime;

/** Abonament Web Push (PWA) al unui utilizator autentificat. */
@Entity
@Table(name = "abonament_push")
public class AbonamentPush {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "utilizator_id", nullable = false)
    private Utilizator utilizator;

    @Column(nullable = false, unique = true, length = 600)
    private String endpoint;

    @Column(name = "cheie_p256dh", nullable = false, length = 255)
    private String cheieP256dh;

    @Column(name = "cheie_auth", nullable = false, length = 255)
    private String cheieAuth;

    @Column(name = "creat_la", nullable = false)
    private LocalDateTime creatLa;

    protected AbonamentPush() {
    }

    public AbonamentPush(Utilizator utilizator, String endpoint, String cheieP256dh,
                         String cheieAuth, LocalDateTime creatLa) {
        this.utilizator = utilizator;
        this.endpoint = endpoint;
        this.cheieP256dh = cheieP256dh;
        this.cheieAuth = cheieAuth;
        this.creatLa = creatLa;
    }

    public void actualizeazaChei(Utilizator utilizator, String p256dh, String auth) {
        this.utilizator = utilizator;
        this.cheieP256dh = p256dh;
        this.cheieAuth = auth;
    }

    public Long getId() {
        return id;
    }

    public Utilizator getUtilizator() {
        return utilizator;
    }

    public String getEndpoint() {
        return endpoint;
    }

    public String getCheieP256dh() {
        return cheieP256dh;
    }

    public String getCheieAuth() {
        return cheieAuth;
    }

    public LocalDateTime getCreatLa() {
        return creatLa;
    }
}
