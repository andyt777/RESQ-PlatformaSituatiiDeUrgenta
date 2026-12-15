package ro.upb.resq.model.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import ro.upb.resq.model.enums.TipIncident;

import java.io.Serial;
import java.io.Serializable;

import static ro.upb.resq.config.Validari.curata;

/** Cerere de declarare a unui incident nou de către coordonator sau administrator. */
public class IncidentRequest implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @NotNull(message = "tipul incidentului este obligatoriu")
    private TipIncident tip;

    @NotBlank(message = "numele incidentului este obligatoriu")
    @Size(max = 150, message = "numele incidentului are cel mult 150 de caractere")
    private String nume;

    @Size(max = 1000, message = "descrierea are cel mult 1000 de caractere")
    private String descriere;

    @NotBlank(message = "județul este obligatoriu")
    private String judetCod;

    @NotBlank(message = "poligonul GeoJSON este obligatoriu")
    @Size(max = 8000, message = "poligonul GeoJSON depășește limita de 8000 de caractere")
    private String poligonGeojson;

    public IncidentRequest() {
    }

    public TipIncident getTip() {
        return tip;
    }

    public void setTip(TipIncident tip) {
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

    public String getJudetCod() {
        return judetCod;
    }

    public void setJudetCod(String judetCod) {
        this.judetCod = curata(judetCod);
    }

    public String getPoligonGeojson() {
        return poligonGeojson;
    }

    public void setPoligonGeojson(String poligonGeojson) {
        this.poligonGeojson = poligonGeojson == null ? null : poligonGeojson.trim();
    }
}
