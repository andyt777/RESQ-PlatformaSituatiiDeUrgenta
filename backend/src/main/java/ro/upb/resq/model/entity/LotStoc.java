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

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Lot de stoc cu dată proprie de expirare, folosit pentru consumul FEFO (First Expired, First Out)
 * la resursele perisabile (IMPLEMENTARE.md — Etapa 3).
 */
@Entity
@Table(name = "lot_stoc")
public class LotStoc {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "stoc_id", nullable = false)
    private Stoc stoc;

    @Column(name = "cod_lot", nullable = false, length = 60)
    private String codLot;

    @Column(nullable = false)
    private int cantitate;

    @Column(name = "data_expirare", nullable = false)
    private LocalDate dataExpirare;

    @Column(name = "creat_la", nullable = false)
    private LocalDateTime creatLa;

    protected LotStoc() {
    }

    public LotStoc(Stoc stoc, String codLot, int cantitate, LocalDate dataExpirare) {
        this.stoc = stoc;
        this.codLot = codLot;
        this.cantitate = cantitate;
        this.dataExpirare = dataExpirare;
        this.creatLa = LocalDateTime.now();
    }

    /** Scade din lot cel mult cât există disponibil și întoarce cantitatea efectiv consumată. */
    public int consuma(int cerut) {
        int luat = Math.min(cantitate, Math.max(0, cerut));
        this.cantitate -= luat;
        return luat;
    }

    public boolean esteExpirat(LocalDate azi) {
        return dataExpirare.isBefore(azi);
    }

    public boolean expiraInCurand(LocalDate azi, int zilePrag) {
        return cantitate > 0 && !esteExpirat(azi) && !dataExpirare.isAfter(azi.plusDays(zilePrag));
    }

    public Long getId() {
        return id;
    }

    public Stoc getStoc() {
        return stoc;
    }

    public String getCodLot() {
        return codLot;
    }

    public int getCantitate() {
        return cantitate;
    }

    public void setCantitate(int cantitate) {
        this.cantitate = cantitate;
    }

    public LocalDate getDataExpirare() {
        return dataExpirare;
    }

    public LocalDateTime getCreatLa() {
        return creatLa;
    }
}
