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

/** Traducere verificată de un om (EN / UA / HU) a unei {@link InstructiuneCetatean}. */
@Entity
@Table(name = "traducere_verificata")
public class TraducereVerificata {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "instructiune_id", nullable = false)
    private InstructiuneCetatean instructiune;

    @Column(nullable = false, length = 8)
    private String limba;

    @Column(nullable = false, length = 200)
    private String titlu;

    @Column(nullable = false, length = 2000)
    private String continut;

    @Column(name = "verificata_de", nullable = false, length = 120)
    private String verificataDe;

    @Column(name = "verificata_la", nullable = false)
    private LocalDateTime verificataLa;

    protected TraducereVerificata() {
    }

    public TraducereVerificata(InstructiuneCetatean instructiune, String limba, String titlu,
                               String continut, String verificataDe, LocalDateTime verificataLa) {
        this.instructiune = instructiune;
        this.limba = limba.toUpperCase();
        this.titlu = titlu;
        this.continut = continut;
        this.verificataDe = verificataDe;
        this.verificataLa = verificataLa;
    }

    public Long getId() {
        return id;
    }

    public InstructiuneCetatean getInstructiune() {
        return instructiune;
    }

    public String getLimba() {
        return limba;
    }

    public String getTitlu() {
        return titlu;
    }

    public String getContinut() {
        return continut;
    }

    public String getVerificataDe() {
        return verificataDe;
    }

    public LocalDateTime getVerificataLa() {
        return verificataLa;
    }
}
