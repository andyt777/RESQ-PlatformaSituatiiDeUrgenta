package ro.upb.resq.model.entity;

import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;
import org.hibernate.annotations.Proxy;
import ro.upb.resq.config.PragImplicit;

import java.time.LocalDate;

@Entity
@Proxy(lazy = false)
@SuppressWarnings("deprecation")
@DiscriminatorValue("ALIMENT")
public final class Aliment extends Resursa {

    @Column(name = "data_expirare")
    private LocalDate dataExpirare;

    protected Aliment() {
    }

    public Aliment(String nume, String unitateMasura, LocalDate dataExpirare) {
        super(nume, unitateMasura);
        this.dataExpirare = dataExpirare;
    }

    public Aliment(String nume, String unitateMasura, int pragAlerta, LocalDate dataExpirare) {
        super(nume, unitateMasura, pragAlerta);
        this.dataExpirare = dataExpirare;
    }

    @Override
    public boolean estePerisabila() {
        return true;
    }

    @Override
    protected int pragImplicit() {
        return PragImplicit.ALIMENT;
    }

    @Override
    public String getTip() {
        return "ALIMENT";
    }

    /** Un aliment expirat nu se mai distribuie. */
    @Override
    public boolean poateFiAlocat() {
        return dataExpirare == null || !dataExpirare.isBefore(LocalDate.now());
    }

    @Override
    public LocalDate getDataExpirare() {
        return dataExpirare;
    }

    public void setDataExpirare(LocalDate dataExpirare) {
        this.dataExpirare = dataExpirare;
    }
}
