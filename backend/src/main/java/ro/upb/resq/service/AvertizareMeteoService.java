package ro.upb.resq.service;

import com.fasterxml.jackson.databind.JsonNode;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClient;
import ro.upb.resq.model.entity.AvertizareMeteo;
import ro.upb.resq.model.entity.Judet;
import ro.upb.resq.repository.AvertizareMeteoRepository;
import ro.upb.resq.repository.JudetRepository;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Preluare avertizări meteo publice (Open-Meteo, gratuit și fără cheie API, cu fallback determinist
 * local când nu există conexiune) pentru pregătirea preventivă a stocurilor (Etapa 6).
 */
@Service
public class AvertizareMeteoService {

    private static final Logger log = LoggerFactory.getLogger(AvertizareMeteoService.class);

    private static final Map<String, double[]> PUNCTE_JUDETE = Map.of(
            "GL", new double[]{45.4353, 28.0080},
            "B", new double[]{44.4268, 26.1025},
            "CJ", new double[]{46.7712, 23.6236},
            "TM", new double[]{45.7489, 21.2087},
            "IS", new double[]{47.1585, 27.6014},
            "CT", new double[]{44.1598, 28.6348}
    );

    public record AvertizareMeteoDto(Long id, String judetCod, String judetNume, String codCuloare,
                                     String fenomen, String mesaj, String sursa,
                                     String recomandareStoc, LocalDateTime valabilaDe,
                                     LocalDateTime valabilaPana, LocalDateTime preluataLa) {}

    private final AvertizareMeteoRepository avertizari;
    private final JudetRepository judete;
    private final RestClient restClient;
    private final boolean apelExternActiv;

    public AvertizareMeteoService(AvertizareMeteoRepository avertizari, JudetRepository judete,
                                  @Value("${resq.meteo.extern-activ:false}") boolean apelExternActiv) {
        this.avertizari = avertizari;
        this.judete = judete;
        this.apelExternActiv = apelExternActiv;
        SimpleClientHttpRequestFactory rf = new SimpleClientHttpRequestFactory();
        rf.setConnectTimeout(1500);
        rf.setReadTimeout(2500);
        this.restClient = RestClient.builder().requestFactory(rf).build();
    }

    @Transactional(readOnly = true)
    public List<AvertizareMeteoDto> listeazaActive(String judetCod) {
        return avertizari.gasesteActive().stream()
                .filter(a -> judetCod == null || judetCod.isBlank()
                        || a.getJudet().getCod().equalsIgnoreCase(judetCod.trim()))
                .map(this::toDto)
                .toList();
    }

    /** Reîmprospătează avertizările din Open-Meteo (sau fallback determinist) pentru județele monitorizate. */
    @Scheduled(fixedDelay = 3_600_000L, initialDelay = 120_000L)
    @SchedulerLock(name = "sincronizareAvertizariMeteo", lockAtLeastFor = "PT1M", lockAtMostFor = "PT10M")
    @Transactional
    public List<AvertizareMeteoDto> sincronizeaza() {
        List<AvertizareMeteo> existente = avertizari.gasesteActive();
        for (AvertizareMeteo a : existente) {
            a.setActiva(false);
        }
        LocalDateTime acum = LocalDateTime.now();
        List<AvertizareMeteo> noi = new ArrayList<>();
        for (Map.Entry<String, double[]> entry : PUNCTE_JUDETE.entrySet()) {
            Judet judet = judete.findByCodIgnoreCase(entry.getKey()).orElse(null);
            if (judet == null) continue;
            AvertizareMeteo detectata = preiaDinOpenMeteoSauFallback(judet, entry.getValue()[0], entry.getValue()[1], acum);
            if (detectata != null) {
                noi.add(avertizari.save(detectata));
            }
        }
        return noi.stream().map(this::toDto).toList();
    }

    private AvertizareMeteo preiaDinOpenMeteoSauFallback(Judet judet, double lat, double lon, LocalDateTime acum) {
        if (apelExternActiv) {
            try {
                String url = "https://api.open-meteo.com/v1/forecast?latitude=" + lat + "&longitude=" + lon
                        + "&daily=precipitation_sum,temperature_2m_max,temperature_2m_min,wind_speed_10m_max&forecast_days=2&timezone=Europe%2FBucharest";
                JsonNode root = restClient.get().uri(url).retrieve().body(JsonNode.class);
                if (root != null && root.has("daily")) {
                    JsonNode d = root.get("daily");
                    double ploaie = d.path("precipitation_sum").path(0).asDouble(0);
                    double vant = d.path("wind_speed_10m_max").path(0).asDouble(0);
                    double tmax = d.path("temperature_2m_max").path(0).asDouble(20);
                    double tmin = d.path("temperature_2m_min").path(0).asDouble(5);
                    if (ploaie >= 35) {
                        return new AvertizareMeteo(judet, ploaie >= 60 ? "ROSU" : "PORTOCALIU",
                                "Ploi abundente și risc de viituri",
                                "Precipitații estimate de " + Math.round(ploaie) + " mm/24h în jud. " + judet.getNume() + ".",
                                "Open-Meteo", acum, acum.plusHours(24));
                    }
                    if (tmax >= 36) {
                        return new AvertizareMeteo(judet, "PORTOCALIU", "Caniculă severă",
                                "Temperaturi de până la " + Math.round(tmax) + "°C în jud. " + judet.getNume() + ".",
                                "Open-Meteo", acum, acum.plusHours(24));
                    }
                    if (tmin <= -10) {
                        return new AvertizareMeteo(judet, "GALBEN", "Ger persistent",
                                "Temperaturi minime până la " + Math.round(tmin) + "°C în jud. " + judet.getNume() + ".",
                                "Open-Meteo", acum, acum.plusHours(24));
                    }
                    if (vant >= 65) {
                        return new AvertizareMeteo(judet, "GALBEN", "Intensificări ale vântului",
                                "Rafale estimate de " + Math.round(vant) + " km/h în jud. " + judet.getNume() + ".",
                                "Open-Meteo", acum, acum.plusHours(18));
                    }
                }
            } catch (Exception ex) {
                log.debug("Open-Meteo indisponibil pentru {}: {}", judet.getCod(), ex.getMessage());
            }
        }
        // Fallback determinist pentru pregătirea stocurilor demo când serviciul extern nu este accesat.
        if ("GL".equalsIgnoreCase(judet.getCod())) {
            return new AvertizareMeteo(judet, "PORTOCALIU", "Ploi torențiale și risc hidrologic",
                    "Avertizare preventivă (fallback local): precipitații abundente în bazinul Prut–Siret (45–60 l/mp).",
                    "Open-Meteo / Fallback local", acum, acum.plusHours(24));
        }
        if ("B".equalsIgnoreCase(judet.getCod())) {
            return new AvertizareMeteo(judet, "GALBEN", "Vânt puternic și disconfort termic",
                    "Avertizare preventivă: pregătire centre termice și puncte de încărcare în București.",
                    "Open-Meteo / Fallback local", acum, acum.plusHours(18));
        }
        return null;
    }

    private String recomandaStoc(String fenomen) {
        String f = fenomen == null ? "" : fenomen.toLowerCase();
        if (f.contains("ploi") || f.contains("viit")) {
            return "Crește stocul de apă potabilă, pături și truse de igienă; verifică voluntarii cu BARCA/4x4.";
        }
        if (f.contains("canicul")) {
            return "Pregătește apă potabilă suplimentară și deschide centrele termice de răcorire.";
        }
        if (f.contains("ger") || f.contains("frig")) {
            return "Verifică centrele termice de încălzire, păturile și generatoarele din punctele de încărcare.";
        }
        return "Verifică stocurile de bază (apă, alimente, baterii) și disponibilitatea punctelor de încărcare.";
    }

    private AvertizareMeteoDto toDto(AvertizareMeteo a) {
        return new AvertizareMeteoDto(a.getId(), a.getJudet().getCod(), a.getJudet().getNume(),
                a.getCodCuloare(), a.getFenomen(), a.getMesaj(), a.getSursa(),
                recomandaStoc(a.getFenomen()), a.getValabilaDe(), a.getValabilaPana(), a.getPreluataLa());
    }
}
