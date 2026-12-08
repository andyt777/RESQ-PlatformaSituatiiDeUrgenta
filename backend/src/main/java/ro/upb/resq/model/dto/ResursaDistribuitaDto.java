package ro.upb.resq.model.dto;

import java.io.Serial;
import java.io.Serializable;

/** Cantitatea totală distribuită (mișcări IESIRE) pentru o resursă într-un raport (SPEC 6.9). */
public class ResursaDistribuitaDto implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long resursaId;
    private String resursaNume;
    private String tipResursa;
    private String unitateMasura;
    private int cantitateDistribuita;

    public ResursaDistribuitaDto() {
    }

    public ResursaDistribuitaDto(Long resursaId, String resursaNume, String tipResursa,
                                 String unitateMasura, int cantitateDistribuita) {
        this.resursaId = resursaId;
        this.resursaNume = resursaNume;
        this.tipResursa = tipResursa;
        this.unitateMasura = unitateMasura;
        this.cantitateDistribuita = cantitateDistribuita;
    }

    public Long getResursaId() {
        return resursaId;
    }

    public void setResursaId(Long resursaId) {
        this.resursaId = resursaId;
    }

    public String getResursaNume() {
        return resursaNume;
    }

    public void setResursaNume(String resursaNume) {
        this.resursaNume = resursaNume;
    }

    public String getTipResursa() {
        return tipResursa;
    }

    public void setTipResursa(String tipResursa) {
        this.tipResursa = tipResursa;
    }

    public String getUnitateMasura() {
        return unitateMasura;
    }

    public void setUnitateMasura(String unitateMasura) {
        this.unitateMasura = unitateMasura;
    }

    public int getCantitateDistribuita() {
        return cantitateDistribuita;
    }

    public void setCantitateDistribuita(int cantitateDistribuita) {
        this.cantitateDistribuita = cantitateDistribuita;
    }
}
