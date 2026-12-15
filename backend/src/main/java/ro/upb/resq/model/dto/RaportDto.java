package ro.upb.resq.model.dto;

import ro.upb.resq.model.enums.NivelUrgenta;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Raport operațional pe județ și perioadă (SPEC 6.9). */
public class RaportDto implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private String judetCod;
    private String judetNume;
    private Long incidentId;
    private String incidentNume;
    private LocalDate de;
    private LocalDate pana;
    private long cereriPrimite;
    private long cereriRezolvate;
    private Double timpMediuRezolvareMinute;
    private double gradMediuOcupare;
    private Map<NivelUrgenta, Long> cereriPeNivel = new LinkedHashMap<>();
    private List<ResursaDistribuitaDto> resurseDistribuite = new ArrayList<>();
    /** Totalul distribuit pe tip de resursă (APA, ALIMENT, ...), în unități cumulate (SPEC 6.9). */
    private Map<String, Long> resurseDistribuitePeTip = new LinkedHashMap<>();
    private List<OcupareAdapostDto> adaposturi = new ArrayList<>();
    private Map<String, Integer> stocuriPeJudete = new LinkedHashMap<>();
    private int totalElementeRaportate;

    public RaportDto() {
    }

    public String getJudetCod() {
        return judetCod;
    }

    public void setJudetCod(String judetCod) {
        this.judetCod = judetCod;
    }

    public String getJudetNume() {
        return judetNume;
    }

    public void setJudetNume(String judetNume) {
        this.judetNume = judetNume;
    }

    public Long getIncidentId() {
        return incidentId;
    }

    public void setIncidentId(Long incidentId) {
        this.incidentId = incidentId;
    }

    public String getIncidentNume() {
        return incidentNume;
    }

    public void setIncidentNume(String incidentNume) {
        this.incidentNume = incidentNume;
    }

    public LocalDate getDe() {
        return de;
    }

    public void setDe(LocalDate de) {
        this.de = de;
    }

    public LocalDate getPana() {
        return pana;
    }

    public void setPana(LocalDate pana) {
        this.pana = pana;
    }

    public long getCereriPrimite() {
        return cereriPrimite;
    }

    public void setCereriPrimite(long cereriPrimite) {
        this.cereriPrimite = cereriPrimite;
    }

    public long getCereriRezolvate() {
        return cereriRezolvate;
    }

    public void setCereriRezolvate(long cereriRezolvate) {
        this.cereriRezolvate = cereriRezolvate;
    }

    public Double getTimpMediuRezolvareMinute() {
        return timpMediuRezolvareMinute;
    }

    public void setTimpMediuRezolvareMinute(Double timpMediuRezolvareMinute) {
        this.timpMediuRezolvareMinute = timpMediuRezolvareMinute;
    }

    public double getGradMediuOcupare() {
        return gradMediuOcupare;
    }

    public void setGradMediuOcupare(double gradMediuOcupare) {
        this.gradMediuOcupare = gradMediuOcupare;
    }

    public Map<NivelUrgenta, Long> getCereriPeNivel() {
        return cereriPeNivel;
    }

    public void setCereriPeNivel(Map<NivelUrgenta, Long> cereriPeNivel) {
        this.cereriPeNivel = cereriPeNivel;
    }

    public List<ResursaDistribuitaDto> getResurseDistribuite() {
        return resurseDistribuite;
    }

    public void setResurseDistribuite(List<ResursaDistribuitaDto> resurseDistribuite) {
        this.resurseDistribuite = resurseDistribuite;
    }

    public Map<String, Long> getResurseDistribuitePeTip() {
        return resurseDistribuitePeTip;
    }

    public void setResurseDistribuitePeTip(Map<String, Long> resurseDistribuitePeTip) {
        this.resurseDistribuitePeTip = resurseDistribuitePeTip;
    }

    public List<OcupareAdapostDto> getAdaposturi() {
        return adaposturi;
    }

    public void setAdaposturi(List<OcupareAdapostDto> adaposturi) {
        this.adaposturi = adaposturi;
    }

    public Map<String, Integer> getStocuriPeJudete() {
        return stocuriPeJudete;
    }

    public void setStocuriPeJudete(Map<String, Integer> stocuriPeJudete) {
        this.stocuriPeJudete = stocuriPeJudete;
    }

    public int getTotalElementeRaportate() {
        return totalElementeRaportate;
    }

    public void setTotalElementeRaportate(int totalElementeRaportate) {
        this.totalElementeRaportate = totalElementeRaportate;
    }
}
