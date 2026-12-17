package ro.upb.resq.model.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/**
 * Jurnal tehnic al apelurilor LLM (fără niciun fel de date personale sau text al cetățenilor),
 * folosit pentru bugetul zilnic de cost și auditarea disponibilității furnizorului.
 */
@Entity
@Table(name = "jurnal_llm")
public class JurnalLlm {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 50)
    private String operatie;

    @Column(nullable = false, length = 30)
    private String furnizor;

    @Column(nullable = false, length = 80)
    private String model;

    @Column(name = "tokeni_intrare", nullable = false)
    private int tokeniIntrare;

    @Column(name = "tokeni_iesire", nullable = false)
    private int tokeniIesire;

    @Column(name = "durata_ms", nullable = false)
    private long durataMs;

    @Column(nullable = false)
    private boolean succes;

    @Column(name = "eroare_scurta", length = 300)
    private String eroareScurta;

    @Column(name = "creat_la", nullable = false)
    private LocalDateTime creatLa;

    protected JurnalLlm() {
    }

    public JurnalLlm(String operatie, String furnizor, String model, int tokeniIntrare,
                     int tokeniIesire, long durataMs, boolean succes, String eroareScurta,
                     LocalDateTime creatLa) {
        this.operatie = operatie;
        this.furnizor = furnizor;
        this.model = model;
        this.tokeniIntrare = tokeniIntrare;
        this.tokeniIesire = tokeniIesire;
        this.durataMs = durataMs;
        this.succes = succes;
        this.eroareScurta = eroareScurta;
        this.creatLa = creatLa;
    }

    public Long getId() {
        return id;
    }

    public String getOperatie() {
        return operatie;
    }

    public String getFurnizor() {
        return furnizor;
    }

    public String getModel() {
        return model;
    }

    public int getTokeniIntrare() {
        return tokeniIntrare;
    }

    public int getTokeniIesire() {
        return tokeniIesire;
    }

    public long getDurataMs() {
        return durataMs;
    }

    public boolean isSucces() {
        return succes;
    }

    public String getEroareScurta() {
        return eroareScurta;
    }

    public LocalDateTime getCreatLa() {
        return creatLa;
    }
}
