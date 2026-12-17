package ro.upb.resq.model.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.io.Serial;
import java.io.Serializable;

/** Corpul cererii de adăugare a unei notițe pe cerere sau misiune. */
public record NotitaRequest(
        @NotBlank(message = "mesajul notiței este obligatoriu")
        @Size(max = 1000, message = "notița are cel mult 1000 de caractere")
        String mesaj
) implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;
}
