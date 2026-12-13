package ro.upb.resq.ml;

import java.io.Serial;
import java.io.Serializable;

/**
 * Prognoza de consum și zile rămase pentru un stoc (POST /predict/stoc).
 * {@code zileRamase} este null când serviciul ML nu poate face o prognoză
 * (consum zilnic estimat &lt;= 0 sau istoric doar cu zerouri): atunci nu se emite nicio alertă.
 */
public class PredictieStocRezultatDto implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long stocId;
    private Long adapostId;
    private double consumZilnicEstimat;
    private Double zileRamase;

    public PredictieStocRezultatDto() {
    }

    public PredictieStocRezultatDto(Long stocId, Long adapostId, double consumZilnicEstimat, Double zileRamase) {
        this.stocId = stocId;
        this.adapostId = adapostId;
        this.consumZilnicEstimat = consumZilnicEstimat;
        this.zileRamase = zileRamase;
    }

    /** True doar pentru un număr finit de zile: null, NaN sau infinit înseamnă „fără prognoză”. */
    public boolean arePrognoza() {
        return zileRamase != null && Double.isFinite(zileRamase);
    }

    public Long getStocId() {
        return stocId;
    }

    public void setStocId(Long stocId) {
        this.stocId = stocId;
    }

    public Long getAdapostId() {
        return adapostId;
    }

    public void setAdapostId(Long adapostId) {
        this.adapostId = adapostId;
    }

    public double getConsumZilnicEstimat() {
        return consumZilnicEstimat;
    }

    public void setConsumZilnicEstimat(double consumZilnicEstimat) {
        this.consumZilnicEstimat = consumZilnicEstimat;
    }

    public Double getZileRamase() {
        return zileRamase;
    }

    public void setZileRamase(Double zileRamase) {
        this.zileRamase = zileRamase;
    }
}
