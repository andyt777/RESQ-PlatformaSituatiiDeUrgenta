package ro.upb.resq.model.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import ro.upb.resq.model.entity.Judet;

import java.io.Serial;
import java.io.Serializable;

import static ro.upb.resq.config.Validari.curata;

/** Județ: folosit atât la listare, cât și ca cerere de creare/editare (id-ul se ignoră la intrare). */
public class JudetDto implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    @NotBlank(message = "codul este obligatoriu")
    @Pattern(regexp = "^[A-Za-z]{1,2}$", message = "codul are una sau două litere (ex. B, CJ)")
    private String cod;

    @NotBlank(message = "numele este obligatoriu")
    @Size(max = 50, message = "numele are cel mult 50 de caractere")
    private String nume;

    public JudetDto() {
    }

    public JudetDto(Long id, String cod, String nume) {
        this.id = id;
        this.cod = cod;
        this.nume = nume;
    }

    public static JudetDto din(Judet judet) {
        return new JudetDto(judet.getId(), judet.getCod(), judet.getNume());
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getCod() {
        return cod;
    }

    public void setCod(String cod) {
        this.cod = curata(cod);
    }

    public String getNume() {
        return nume;
    }

    public void setNume(String nume) {
        this.nume = curata(nume);
    }
}
