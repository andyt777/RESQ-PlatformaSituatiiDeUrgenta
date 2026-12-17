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

/** Token de reînnoire (stocat exclusiv ca hash SHA-256; valoarea brută circulă doar în cookie HttpOnly). */
@Entity
@Table(name = "refresh_token")
public class RefreshToken {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "token_hash", nullable = false, unique = true, length = 64)
    private String tokenHash;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "utilizator_id", nullable = false)
    private Utilizator utilizator;

    @Column(name = "creat_la", nullable = false)
    private LocalDateTime creatLa;

    @Column(name = "expira_la", nullable = false)
    private LocalDateTime expiraLa;

    @Column(nullable = false)
    private boolean revocat;

    protected RefreshToken() {
    }

    public RefreshToken(String tokenHash, Utilizator utilizator, LocalDateTime creatLa, LocalDateTime expiraLa) {
        this.tokenHash = tokenHash;
        this.utilizator = utilizator;
        this.creatLa = creatLa;
        this.expiraLa = expiraLa;
        this.revocat = false;
    }

    public Long getId() { return id; }
    public String getTokenHash() { return tokenHash; }
    public Utilizator getUtilizator() { return utilizator; }
    public LocalDateTime getCreatLa() { return creatLa; }
    public LocalDateTime getExpiraLa() { return expiraLa; }
    public boolean isRevocat() { return revocat; }
    public void setRevocat(boolean revocat) { this.revocat = revocat; }
}
