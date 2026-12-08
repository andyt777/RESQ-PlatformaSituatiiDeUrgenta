package ro.upb.resq.ml;

import java.io.Serial;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/** Un grup de cereri posibile duplicate returnat de POST /detect/duplicate. */
public class GrupDuplicatMlDto implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private List<Long> cereriIds = new ArrayList<>();
    private double scorSimilaritate;

    public GrupDuplicatMlDto() {
    }

    public GrupDuplicatMlDto(List<Long> cereriIds, double scorSimilaritate) {
        this.cereriIds = cereriIds == null ? new ArrayList<>() : new ArrayList<>(cereriIds);
        this.scorSimilaritate = scorSimilaritate;
    }

    public List<Long> getCereriIds() {
        return cereriIds;
    }

    public void setCereriIds(List<Long> cereriIds) {
        this.cereriIds = cereriIds == null ? new ArrayList<>() : cereriIds;
    }

    public double getScorSimilaritate() {
        return scorSimilaritate;
    }

    public void setScorSimilaritate(double scorSimilaritate) {
        this.scorSimilaritate = scorSimilaritate;
    }
}
