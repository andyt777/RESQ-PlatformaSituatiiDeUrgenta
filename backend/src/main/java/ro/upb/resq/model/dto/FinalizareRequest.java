package ro.upb.resq.model.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

import java.io.Serial;
import java.io.Serializable;

/** Codul dat de persoana ajutată voluntarului, la primirea ajutorului. */
public class FinalizareRequest implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @NotBlank(message = "codul de confirmare este obligatoriu")
    @Pattern(regexp = "^\\d{6}$", message = "codul de confirmare are 6 cifre")
    private String codConfirmare;

    public FinalizareRequest() {
    }

    public FinalizareRequest(String codConfirmare) {
        this.codConfirmare = codConfirmare;
    }

    public String getCodConfirmare() {
        return codConfirmare;
    }

    public void setCodConfirmare(String codConfirmare) {
        this.codConfirmare = codConfirmare == null ? null : codConfirmare.strip();
    }
}
