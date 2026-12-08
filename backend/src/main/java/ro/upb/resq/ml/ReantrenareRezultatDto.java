package ro.upb.resq.ml;

import java.io.Serial;
import java.io.Serializable;

/** Rezultatul reantrenării modelului de urgență (POST /retrain/urgenta). */
public class ReantrenareRezultatDto implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private boolean acceptat;
    private int versiuneActiva;
    private double f1Vechi;
    private double f1Nou;
    private int corecturiPrimite;
    private String motiv;

    public ReantrenareRezultatDto() {
    }

    public ReantrenareRezultatDto(boolean acceptat, int versiuneActiva, double f1Vechi, double f1Nou,
                                  int corecturiPrimite, String motiv) {
        this.acceptat = acceptat;
        this.versiuneActiva = versiuneActiva;
        this.f1Vechi = f1Vechi;
        this.f1Nou = f1Nou;
        this.corecturiPrimite = corecturiPrimite;
        this.motiv = motiv;
    }

    public boolean isAcceptat() {
        return acceptat;
    }

    public void setAcceptat(boolean acceptat) {
        this.acceptat = acceptat;
    }

    public int getVersiuneActiva() {
        return versiuneActiva;
    }

    public void setVersiuneActiva(int versiuneActiva) {
        this.versiuneActiva = versiuneActiva;
    }

    public double getF1Vechi() {
        return f1Vechi;
    }

    public void setF1Vechi(double f1Vechi) {
        this.f1Vechi = f1Vechi;
    }

    public double getF1Nou() {
        return f1Nou;
    }

    public void setF1Nou(double f1Nou) {
        this.f1Nou = f1Nou;
    }

    public int getCorecturiPrimite() {
        return corecturiPrimite;
    }

    public void setCorecturiPrimite(int corecturiPrimite) {
        this.corecturiPrimite = corecturiPrimite;
    }

    public String getMotiv() {
        return motiv;
    }

    public void setMotiv(String motiv) {
        this.motiv = motiv;
    }
}
