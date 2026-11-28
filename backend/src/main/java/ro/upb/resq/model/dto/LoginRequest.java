package ro.upb.resq.model.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.io.Serial;
import java.io.Serializable;

import static ro.upb.resq.config.Validari.curata;

public class LoginRequest implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @NotBlank(message = "emailul este obligatoriu")
    @Size(max = 150, message = "emailul este prea lung")
    private String email;

    @NotBlank(message = "parola este obligatorie")
    @Size(max = 72, message = "parola este prea lungă")
    private String parola;

    public LoginRequest() {
    }

    public LoginRequest(String email, String parola) {
        this.email = curata(email);
        this.parola = parola;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = curata(email);
    }

    public String getParola() {
        return parola;
    }

    public void setParola(String parola) {
        this.parola = parola;
    }
}
