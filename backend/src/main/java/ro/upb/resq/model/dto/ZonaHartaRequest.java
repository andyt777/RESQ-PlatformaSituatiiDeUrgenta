package ro.upb.resq.model.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import ro.upb.resq.model.enums.TipZonaHarta;

import java.io.Serial;
import java.io.Serializable;

import static ro.upb.resq.config.Validari.curata;

/** Cerere de adăugare a unei zone pe harta unui incident. */
public class ZonaHartaRequest implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @NotNull(message = "tipul zonei este obligatoriu")
    private TipZonaHarta tip;

    @NotBlank(message = "numele zonei este obligatoriu")
    @Size(max = 150, message = "numele zonei are cel mult 150 de caractere")
    private String nume;

    @Size(max = 500, message = "descrierea are cel mult 500 de caractere")
    private String descriere;

    @NotBlank(message = "geometria GeoJSON este obligatorie")
    @Size(max = 8000, message = "geometria GeoJSON depășește limita de 8000 de caractere")
    private String geometrieGeojson;

    public ZonaHartaRequest() {
    }

    public TipZonaHarta getTip() {
        return tip;
    }

    public void setTip(TipZonaHarta tip) {
        this.tip = tip;
    }

    public String getNume() {
        return nume;
    }

    public void setNume(String nume) {
        this.nume = curata(nume);
    }

    public String getDescriere() {
        return descriere;
    }

    public void setDescriere(String descriere) {
        this.descriere = curata(descriere);
    }

    public String getGeometrieGeojson() {
        return geometrieGeojson;
    }

    public void setGeometrieGeojson(String geometrieGeojson) {
        this.geometrieGeojson = geometrieGeojson == null ? null : geometrieGeojson.trim();
    }
}
