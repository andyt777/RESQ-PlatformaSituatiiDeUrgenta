package ro.upb.resq.ml;

import ro.upb.resq.model.enums.NivelUrgenta;

import java.io.Serial;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/** Rezultatul clasificării urgenței din text (POST /predict/urgenta). */
public class PredictieUrgentaDto implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private NivelUrgenta nivelSugerat;
    private double incredere;
    private List<String> cuvinteCheie = new ArrayList<>();

    public PredictieUrgentaDto() {
    }

    public PredictieUrgentaDto(NivelUrgenta nivelSugerat, double incredere, List<String> cuvinteCheie) {
        this.nivelSugerat = nivelSugerat;
        this.incredere = incredere;
        this.cuvinteCheie = cuvinteCheie == null ? new ArrayList<>() : new ArrayList<>(cuvinteCheie);
    }

    public NivelUrgenta getNivelSugerat() {
        return nivelSugerat;
    }

    public void setNivelSugerat(NivelUrgenta nivelSugerat) {
        this.nivelSugerat = nivelSugerat;
    }

    public double getIncredere() {
        return incredere;
    }

    public void setIncredere(double incredere) {
        this.incredere = incredere;
    }

    public List<String> getCuvinteCheie() {
        return cuvinteCheie;
    }

    public void setCuvinteCheie(List<String> cuvinteCheie) {
        this.cuvinteCheie = cuvinteCheie == null ? new ArrayList<>() : cuvinteCheie;
    }
}
