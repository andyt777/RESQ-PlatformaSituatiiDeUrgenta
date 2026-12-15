package ro.upb.resq.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import ro.upb.resq.model.enums.TipIncident;

import java.io.IOException;
import java.io.InputStream;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Pattern Factory (IMPLEMENTARE.md — Etapa 2): încarcă, validează la pornire și livrează
 * configurarea operațională pentru fiecare {@link TipIncident} din fișierele JSON ale classpath-ului.
 */
@Component
public class ConfigurareIncidentFactory {

    private final Map<TipIncident, ConfigurareIncident> configurari;

    public ConfigurareIncidentFactory(ObjectMapper json) {
        Map<TipIncident, ConfigurareIncident> incarcate = new EnumMap<>(TipIncident.class);
        for (TipIncident tip : TipIncident.values()) {
            String cale = "incidente/" + tip.name().toLowerCase(Locale.ROOT) + ".json";
            ConfigurareIncident cfg = incarcaSiValideaza(json, cale, tip);
            incarcate.put(tip, cfg);
        }
        this.configurari = Map.copyOf(incarcate);
    }

    /** Returnează configurarea validată pentru tipul de incident dat. */
    public ConfigurareIncident pentruTip(TipIncident tip) {
        if (tip == null) {
            throw new IllegalArgumentException("Tipul incidentului nu poate fi null.");
        }
        ConfigurareIncident cfg = configurari.get(tip);
        if (cfg == null) {
            throw new IllegalStateException("Lipsește configurarea pentru tipul de incident: " + tip);
        }
        return cfg;
    }

    /** Toate configurările de incidente, în ordinea declarării enum-ului TipIncident. */
    public List<ConfigurareIncident> toate() {
        return List.of(TipIncident.values()).stream().map(this::pentruTip).toList();
    }

    private static ConfigurareIncident incarcaSiValideaza(ObjectMapper json, String cale, TipIncident tipAsteptat) {
        ClassPathResource resursa = new ClassPathResource(cale);
        if (!resursa.exists()) {
            throw new IllegalStateException("Fișierul de configurare lipsește din classpath: " + cale);
        }
        try (InputStream in = resursa.getInputStream()) {
            ConfigurareIncident cfg = json.readValue(in, ConfigurareIncident.class);
            valideaza(cfg, tipAsteptat, cale);
            return cfg;
        } catch (IOException ex) {
            throw new IllegalStateException("Configurare incident invalidă în " + cale + ": " + ex.getMessage(), ex);
        }
    }

    private static void valideaza(ConfigurareIncident cfg, TipIncident tipAsteptat, String cale) {
        if (cfg == null || cfg.tip() != tipAsteptat) {
            throw new IllegalStateException("Tipul din " + cale + " nu corespunde cu " + tipAsteptat);
        }
        if (cfg.denumire() == null || cfg.denumire().isBlank()) {
            throw new IllegalStateException("Lipsește denumirea în " + cale);
        }
        if (cfg.intrebariSuplimentare() == null || cfg.intrebariSuplimentare().isEmpty()) {
            throw new IllegalStateException("Lipsesc întrebările suplimentare în " + cale);
        }
        if (cfg.resurseRecomandate() == null || cfg.resurseRecomandate().isEmpty()) {
            throw new IllegalStateException("Lipsesc resursele recomandate în " + cale);
        }
        if (cfg.straturiHarta() == null || cfg.straturiHarta().isEmpty()) {
            throw new IllegalStateException("Lipsesc straturile de hartă în " + cale);
        }
        if (cfg.pragOreZonaTacuta() < 1 || cfg.pragOreZonaTacuta() > 72) {
            throw new IllegalStateException("pragOreZonaTacuta invalid în " + cale);
        }
    }
}
