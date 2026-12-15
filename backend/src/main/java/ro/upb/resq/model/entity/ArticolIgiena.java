package ro.upb.resq.model.entity;

import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;
import org.hibernate.annotations.Proxy;
import ro.upb.resq.config.PragImplicit;

@Entity
@Proxy(lazy = false)
@SuppressWarnings("deprecation")
@DiscriminatorValue("ARTICOL_IGIENA")
public final class ArticolIgiena extends Resursa {

    protected ArticolIgiena() {
    }

    public ArticolIgiena(String nume, String unitateMasura) {
        super(nume, unitateMasura);
    }

    public ArticolIgiena(String nume, String unitateMasura, int pragAlerta) {
        super(nume, unitateMasura, pragAlerta);
    }

    @Override
    public boolean estePerisabila() {
        return false;
    }

    @Override
    protected int pragImplicit() {
        return PragImplicit.ARTICOL_IGIENA;
    }

    @Override
    public String getTip() {
        return "ARTICOL_IGIENA";
    }
}
