package ro.upb.resq.model.entity;

import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;
import org.hibernate.annotations.Proxy;
import ro.upb.resq.config.PragImplicit;

@Entity
@Proxy(lazy = false)
@SuppressWarnings("deprecation")
@DiscriminatorValue("APA")
public final class Apa extends Resursa {

    protected Apa() {
    }

    public Apa(String nume, String unitateMasura) {
        super(nume, unitateMasura);
    }

    public Apa(String nume, String unitateMasura, int pragAlerta) {
        super(nume, unitateMasura, pragAlerta);
    }

    @Override
    public boolean estePerisabila() {
        return false;
    }

    @Override
    protected int pragImplicit() {
        return PragImplicit.APA;
    }

    @Override
    public String getTip() {
        return "APA";
    }
}
