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

import java.time.Duration;
import java.time.LocalDateTime;

/** Tură de lucru a unui voluntar, folosită pentru limita de efort (ore lucrate & misiuni pe tură). */
@Entity
@Table(name = "tura_voluntar")
public class TuraVoluntar {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "voluntar_id", nullable = false)
    private Voluntar voluntar;

    @Column(name = "data_start", nullable = false)
    private LocalDateTime dataStart;

    @Column(name = "data_sfarsit")
    private LocalDateTime dataSfarsit;

    @Column(name = "prag_ore", nullable = false)
    private int pragOre;

    @Column(name = "prag_misiuni", nullable = false)
    private int pragMisiuni;

    @Column(name = "misiuni_finalizate", nullable = false)
    private int misiuniFinalizate;

    @Column(nullable = false)
    private boolean activa = true;

    protected TuraVoluntar() {
    }

    public TuraVoluntar(Voluntar voluntar, LocalDateTime dataStart, int pragOre, int pragMisiuni) {
        this.voluntar = voluntar;
        this.dataStart = dataStart;
        this.pragOre = pragOre;
        this.pragMisiuni = pragMisiuni;
        this.misiuniFinalizate = 0;
        this.activa = true;
    }

    public double oreLucrate(LocalDateTime acum) {
        LocalDateTime sfarsit = activa ? acum : (dataSfarsit != null ? dataSfarsit : acum);
        long minute = Math.max(0, Duration.between(dataStart, sfarsit).toMinutes());
        return Math.round((minute / 60.0) * 100.0) / 100.0;
    }

    public boolean estePestePrag(LocalDateTime acum) {
        return oreLucrate(acum) >= pragOre || misiuniFinalizate >= pragMisiuni;
    }

    public boolean esteAproapeDePrag(LocalDateTime acum) {
        return estePestePrag(acum)
                || oreLucrate(acum) >= pragOre * 0.75
                || misiuniFinalizate >= Math.max(1, pragMisiuni - 1);
    }

    public void inregistreazaMisiuneFinalizata() {
        this.misiuniFinalizate++;
    }

    public void inchide(LocalDateTime acum) {
        this.activa = false;
        this.dataSfarsit = acum;
    }

    public Long getId() {
        return id;
    }

    public Voluntar getVoluntar() {
        return voluntar;
    }

    public LocalDateTime getDataStart() {
        return dataStart;
    }

    public LocalDateTime getDataSfarsit() {
        return dataSfarsit;
    }

    public int getPragOre() {
        return pragOre;
    }

    public int getPragMisiuni() {
        return pragMisiuni;
    }

    public int getMisiuniFinalizate() {
        return misiuniFinalizate;
    }

    public boolean isActiva() {
        return activa;
    }
}
