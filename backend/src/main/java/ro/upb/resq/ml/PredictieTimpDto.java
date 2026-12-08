package ro.upb.resq.ml;

import java.io.Serial;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/** Estimarea timpului de rezolvare în minute (POST /predict/timp-rezolvare). */
public class PredictieTimpDto implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private int minuteEstimate;
    private List<Integer> interval = new ArrayList<>();

    public PredictieTimpDto() {
    }

    public PredictieTimpDto(int minuteEstimate, List<Integer> interval) {
        this.minuteEstimate = minuteEstimate;
        this.interval = interval == null ? new ArrayList<>() : new ArrayList<>(interval);
    }

    public int getMinuteEstimate() {
        return minuteEstimate;
    }

    public void setMinuteEstimate(int minuteEstimate) {
        this.minuteEstimate = minuteEstimate;
    }

    public List<Integer> getInterval() {
        return interval;
    }

    public void setInterval(List<Integer> interval) {
        this.interval = interval == null ? new ArrayList<>() : interval;
    }
}
