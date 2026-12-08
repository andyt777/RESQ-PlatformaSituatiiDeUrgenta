package ro.upb.resq.ml;

import java.io.Serial;
import java.io.Serializable;

/** Prognoza de consum și zile rămase pentru un stoc (POST /predict/stoc). */
public class PredictieStocRezultatDto implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long stocId;
    private Long adapostId;
    private double consumZilnicEstimat;
    private double zileRamase;

    public PredictieStocRezultatDto() {
    }

    public PredictieStocRezultatDto(Long stocId, Long adapostId, double consumZilnicEstimat, double zileRamase) {
        this.stocId = stocId;
        this.adapostId = adapostId;
        this.consumZilnicEstimat = consumZilnicEstimat;
        this.zileRamase = zileRamase;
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

    public double getZileRamase() {
        return zileRamase;
    }

    public void setZileRamase(double zileRamase) {
        this.zileRamase = zileRamase;
    }
}
