package ro.upb.resq.model.dto;

import ro.upb.resq.model.entity.Resursa;
import ro.upb.resq.model.entity.Stoc;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public class StocDto implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;
    private Long adapostId;
    private Long resursaId;
    private String resursaNume;
    private String tipResursa;
    private String unitateMasura;
    private int cantitate;
    private int pragAlerta;
    private boolean subPrag;
    private boolean perisabila;
    private LocalDate dataExpirare;
    private LocalDateTime dataActualizare;
    /** Prognoza ML (Etapa 5); null când serviciul ML lipsește. */
    private Double zileRamase;
    /** Estimare deterministă în ore din rata ieșirilor recente (fără ML — Etapa 3). */
    private Double oreRamaseEstimat;
    /** Loturi active ordonate FEFO (Etapa 3). */
    private List<LotStocDto> loturi = List.of();

    public StocDto() {
    }

    public static StocDto din(Stoc stoc) {
        Resursa resursa = stoc.getResursa();
        StocDto dto = new StocDto();
        dto.id = stoc.getId();
        dto.adapostId = stoc.getAdapost().getId();
        dto.resursaId = resursa.getId();
        dto.resursaNume = resursa.getNume();
        dto.tipResursa = resursa.getTip();
        dto.unitateMasura = resursa.getUnitateMasura();
        dto.cantitate = stoc.getCantitate();
        dto.pragAlerta = resursa.getPragAlerta();
        dto.subPrag = stoc.esteSubPrag();
        dto.perisabila = resursa.estePerisabila();
        dto.dataExpirare = resursa.getDataExpirare(); // polimorfic: null la neperisabile
        dto.dataActualizare = stoc.getDataActualizare();
        return dto;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getAdapostId() {
        return adapostId;
    }

    public void setAdapostId(Long adapostId) {
        this.adapostId = adapostId;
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

    public int getCantitate() {
        return cantitate;
    }

    public void setCantitate(int cantitate) {
        this.cantitate = cantitate;
    }

    public int getPragAlerta() {
        return pragAlerta;
    }

    public void setPragAlerta(int pragAlerta) {
        this.pragAlerta = pragAlerta;
    }

    public boolean isSubPrag() {
        return subPrag;
    }

    public void setSubPrag(boolean subPrag) {
        this.subPrag = subPrag;
    }

    public boolean isPerisabila() {
        return perisabila;
    }

    public void setPerisabila(boolean perisabila) {
        this.perisabila = perisabila;
    }

    public LocalDate getDataExpirare() {
        return dataExpirare;
    }

    public void setDataExpirare(LocalDate dataExpirare) {
        this.dataExpirare = dataExpirare;
    }

    public LocalDateTime getDataActualizare() {
        return dataActualizare;
    }

    public void setDataActualizare(LocalDateTime dataActualizare) {
        this.dataActualizare = dataActualizare;
    }

    public Double getZileRamase() {
        return zileRamase;
    }

    public void setZileRamase(Double zileRamase) {
        this.zileRamase = zileRamase;
    }

    public Double getOreRamaseEstimat() {
        return oreRamaseEstimat;
    }

    public void setOreRamaseEstimat(Double oreRamaseEstimat) {
        this.oreRamaseEstimat = oreRamaseEstimat;
    }

    public List<LotStocDto> getLoturi() {
        return loturi;
    }

    public void setLoturi(List<LotStocDto> loturi) {
        this.loturi = loturi == null ? List.of() : loturi;
    }
}
