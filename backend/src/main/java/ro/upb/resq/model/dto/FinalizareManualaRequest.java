package ro.upb.resq.model.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.io.Serial;
import java.io.Serializable;

import static ro.upb.resq.config.Validari.curata;

/** Finalizare fără cod (cetățeanul și-a pierdut codul): motivul ajunge în jurnalul de audit. */
public class FinalizareManualaRequest implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @NotBlank(message = "motivul este obligatoriu")
    @Size(min = 5, max = 500, message = "motivul are între 5 și 500 de caractere")
    private String motiv;

    public FinalizareManualaRequest() {
    }

    public FinalizareManualaRequest(String motiv) {
        this.motiv = curata(motiv);
    }

    public String getMotiv() {
        return motiv;
    }

    public void setMotiv(String motiv) {
        this.motiv = curata(motiv);
    }
}
