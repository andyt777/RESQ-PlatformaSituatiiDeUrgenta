package ro.upb.resq.model.entity;

import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;
import ro.upb.resq.config.PragImplicit;

@Entity
@DiscriminatorValue("APA")
public class Apa extends Resursa {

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
