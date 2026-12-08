package ro.upb.resq.model.dto;

import ro.upb.resq.model.entity.ActiuneOffline;
import ro.upb.resq.model.enums.TipActiuneOffline;

import java.io.Serial;
import java.io.Serializable;

/** Rezultatul procesării unei singure acțiuni offline. */
public class RezultatActiuneOfflineDto implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private String id;
    private Long misiuneId;
    private TipActiuneOffline tip;
    private boolean succes;
    private boolean duplicat;
    private String mesaj;
    private MisiuneDto misiune;

    public RezultatActiuneOfflineDto() {
    }

    public static RezultatActiuneOfflineDto reusita(ActiuneOfflineRequest actiune, MisiuneDto misiune) {
        RezultatActiuneOfflineDto dto = new RezultatActiuneOfflineDto();
        dto.id = actiune.getId();
        dto.misiuneId = actiune.getMisiuneId();
        dto.tip = actiune.getTip();
        dto.succes = true;
        dto.duplicat = false;
        dto.mesaj = "Acțiune sincronizată.";
        dto.misiune = misiune;
        return dto;
    }

    public static RezultatActiuneOfflineDto esuata(ActiuneOfflineRequest actiune, String mesaj) {
        RezultatActiuneOfflineDto dto = new RezultatActiuneOfflineDto();
        dto.id = actiune.getId();
        dto.misiuneId = actiune.getMisiuneId();
        dto.tip = actiune.getTip();
        dto.succes = false;
        dto.duplicat = false;
        dto.mesaj = mesaj;
        return dto;
    }

    public static RezultatActiuneOfflineDto dejaProcesata(ActiuneOffline existenta) {
        RezultatActiuneOfflineDto dto = new RezultatActiuneOfflineDto();
        dto.id = existenta.getCodActiune();
        dto.misiuneId = existenta.getMisiuneId();
        dto.tip = existenta.getTip();
        dto.succes = existenta.isSucces();
        dto.duplicat = true;
        dto.mesaj = existenta.getMesaj() == null
                ? "Acțiune deja procesată."
                : existenta.getMesaj() + " (deja procesată)";
        return dto;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public Long getMisiuneId() {
        return misiuneId;
    }

    public void setMisiuneId(Long misiuneId) {
        this.misiuneId = misiuneId;
    }

    public TipActiuneOffline getTip() {
        return tip;
    }

    public void setTip(TipActiuneOffline tip) {
        this.tip = tip;
    }

    public boolean isSucces() {
        return succes;
    }

    public void setSucces(boolean succes) {
        this.succes = succes;
    }

    public boolean isDuplicat() {
        return duplicat;
    }

    public void setDuplicat(boolean duplicat) {
        this.duplicat = duplicat;
    }

    public String getMesaj() {
        return mesaj;
    }

    public void setMesaj(String mesaj) {
        this.mesaj = mesaj;
    }

    public MisiuneDto getMisiune() {
        return misiune;
    }

    public void setMisiune(MisiuneDto misiune) {
        this.misiune = misiune;
    }
}
