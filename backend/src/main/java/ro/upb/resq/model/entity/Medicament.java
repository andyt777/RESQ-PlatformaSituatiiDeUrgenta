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
@DiscriminatorValue("MEDICAMENT")
public final class Medicament extends Resursa {

    @Column(name = "data_expirare")
    private LocalDate dataExpirare;

    protected Medicament() {
    }

    public Medicament(String nume, String unitateMasura, LocalDate dataExpirare) {
        super(nume, unitateMasura);
        this.dataExpirare = dataExpirare;
    }

    public Medicament(String nume, String unitateMasura, int pragAlerta, LocalDate dataExpirare) {
        super(nume, unitateMasura, pragAlerta);
        this.dataExpirare = dataExpirare;
    }

    @Override
    public boolean estePerisabila() {
        return true;
    }

    @Override
    protected int pragImplicit() {
        return PragImplicit.MEDICAMENT;
    }

    @Override
    public String getTip() {
        return "MEDICAMENT";
    }

    /** Un medicament expirat nu se mai distribuie. */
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
