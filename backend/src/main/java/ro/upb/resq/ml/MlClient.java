package ro.upb.resq.ml;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import ro.upb.resq.model.enums.NivelUrgenta;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Client HTTP către serviciul ML separat (SPEC 8.8).
 * Folosește RestClient cu timeout de 2 secunde; la orice eroare de rețea scrie un warning
 * în log și nu aruncă excepții către utilizatorul final.
 */
@Component
public class MlClient {

    private static final Logger log = LoggerFactory.getLogger(MlClient.class);

    private static final ParameterizedTypeReference<Map<String, Object>> TIP_MAP =
            new ParameterizedTypeReference<>() {};

    private final MlProperties config;
    private final RestClient restClient;

    public MlClient(MlProperties config) {
        this.config = config;
        int timeoutMs = (int) Math.max(200, config.timeout().toMillis());
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(timeoutMs);
        factory.setReadTimeout(timeoutMs);
        this.restClient = RestClient.builder()
                .baseUrl(config.baseUrl())
                .requestFactory(factory)
                .build();
    }

    /** Clasificarea urgenței din descrierea cererii (POST /predict/urgenta). */
    public Optional<PredictieUrgentaDto> clasificaUrgenta(String descriere) {
        if (!config.activ()) {
            return Optional.empty();
        }
        try {
            PredictieUrgentaDto raspuns = restClient.post()
                    .uri("/predict/urgenta")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("descriere", descriere))
                    .retrieve()
                    .body(PredictieUrgentaDto.class);
            return Optional.ofNullable(raspuns);
        } catch (RuntimeException ex) {
            log.warn("Serviciul ML indisponibil la /predict/urgenta: {}", ex.getMessage());
            return Optional.empty();
        }
    }

    /** Estimarea timpului de rezolvare în minute (POST /predict/timp-rezolvare). */
    public Optional<PredictieTimpDto> estimeazaTimp(NivelUrgenta nivelUrgenta, String judetCod,
                                                    int nrPersoane, boolean areRaniti, int oraDinZi,
                                                    long cereriActiveJudet, long voluntariDisponibiliJudet) {
        if (!config.activ()) {
            return Optional.empty();
        }
        try {
            Map<String, Object> corp = new LinkedHashMap<>();
            corp.put("nivelUrgenta", nivelUrgenta.name());
            corp.put("judetCod", judetCod);
            corp.put("nrPersoane", nrPersoane);
            corp.put("areRaniti", areRaniti);
            corp.put("oraDinZi", oraDinZi);
            corp.put("cereriActiveJudet", cereriActiveJudet);
            corp.put("voluntariDisponibiliJudet", voluntariDisponibiliJudet);

            PredictieTimpDto raspuns = restClient.post()
                    .uri("/predict/timp-rezolvare")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(corp)
                    .retrieve()
                    .body(PredictieTimpDto.class);
            return Optional.ofNullable(raspuns);
        } catch (RuntimeException ex) {
            log.warn("Serviciul ML indisponibil la /predict/timp-rezolvare: {}", ex.getMessage());
            return Optional.empty();
        }
    }

    /** Prognoza consumului de stoc în lot (POST /predict/stoc). */
    public List<PredictieStocRezultatDto> prognozeazaStocuri(List<Map<String, Object>> stocuri) {
        if (!config.activ() || stocuri == null || stocuri.isEmpty()) {
            return List.of();
        }
        try {
            PredictieStocWrapper raspuns = restClient.post()
                    .uri("/predict/stoc")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("stocuri", stocuri))
                    .retrieve()
                    .body(PredictieStocWrapper.class);
            return raspuns == null || raspuns.getPrognoze() == null ? List.of() : raspuns.getPrognoze();
        } catch (RuntimeException ex) {
            log.warn("Serviciul ML indisponibil la /predict/stoc: {}", ex.getMessage());
            return List.of();
        }
    }

    /** Detectarea cererilor duplicate dintr-un județ (POST /detect/duplicate). */
    public List<GrupDuplicatMlDto> detecteazaDuplicate(List<Map<String, Object>> cereri) {
        if (!config.activ() || cereri == null || cereri.size() < 2) {
            return List.of();
        }
        try {
            DetectieDuplicateWrapper raspuns = restClient.post()
                    .uri("/detect/duplicate")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("cereri", cereri))
                    .retrieve()
                    .body(DetectieDuplicateWrapper.class);
            return raspuns == null || raspuns.getGrupuri() == null ? List.of() : raspuns.getGrupuri();
        } catch (RuntimeException ex) {
            log.warn("Serviciul ML indisponibil la /detect/duplicate: {}", ex.getMessage());
            return List.of();
        }
    }

    /** Reantrenarea modelului de urgență cu corecturile coordonatorilor (POST /retrain/urgenta). */
    public Optional<ReantrenareRezultatDto> reantreneazaUrgenta(List<Map<String, Object>> corecturi) {
        if (!config.activ()) {
            return Optional.empty();
        }
        try {
            ReantrenareRezultatDto raspuns = restClient.post()
                    .uri("/retrain/urgenta")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("corecturi", corecturi, "pondereCorecturi", 3.0))
                    .retrieve()
                    .body(ReantrenareRezultatDto.class);
            return Optional.ofNullable(raspuns);
        } catch (RuntimeException ex) {
            log.warn("Serviciul ML indisponibil la /retrain/urgenta: {}", ex.getMessage());
            return Optional.empty();
        }
    }

    /** Raportul de metrici al modelelor (GET /metrici). */
    public Optional<Map<String, Object>> metrici() {
        if (!config.activ()) {
            return Optional.empty();
        }
        try {
            Map<String, Object> raspuns = restClient.get()
                    .uri("/metrici")
                    .retrieve()
                    .body(TIP_MAP);
            return Optional.ofNullable(raspuns);
        } catch (RuntimeException ex) {
            log.warn("Serviciul ML indisponibil la /metrici: {}", ex.getMessage());
            return Optional.empty();
        }
    }

    /** Verificarea stării serviciului ML (GET /health). */
    public MlHealthDto health() {
        if (!config.activ()) {
            return MlHealthDto.indisponibil();
        }
        try {
            HealthWrapper raspuns = restClient.get()
                    .uri("/health")
                    .retrieve()
                    .body(HealthWrapper.class);
            if (raspuns != null && "ok".equalsIgnoreCase(raspuns.getStatus())) {
                return MlHealthDto.activ(raspuns.isModeleIncarcate(), raspuns.getVersiuneUrgenta());
            }
            return MlHealthDto.indisponibil();
        } catch (RuntimeException ex) {
            log.warn("Serviciul ML indisponibil la /health: {}", ex.getMessage());
            return MlHealthDto.indisponibil();
        }
    }

    // ---- Wrapper-e interne pentru deserializarea răspunsurilor JSON ----

    static class PredictieStocWrapper {
        private List<PredictieStocRezultatDto> prognoze = new ArrayList<>();

        public List<PredictieStocRezultatDto> getPrognoze() {
            return prognoze;
        }

        public void setPrognoze(List<PredictieStocRezultatDto> prognoze) {
            this.prognoze = prognoze;
        }
    }

    static class DetectieDuplicateWrapper {
        private List<GrupDuplicatMlDto> grupuri = new ArrayList<>();

        public List<GrupDuplicatMlDto> getGrupuri() {
            return grupuri;
        }

        public void setGrupuri(List<GrupDuplicatMlDto> grupuri) {
            this.grupuri = grupuri;
        }
    }

    static class HealthWrapper {
        private String status;
        private boolean modeleIncarcate;
        private int versiuneUrgenta;

        public String getStatus() {
            return status;
        }

        public void setStatus(String status) {
            this.status = status;
        }

        public boolean isModeleIncarcate() {
            return modeleIncarcate;
        }

        public void setModeleIncarcate(boolean modeleIncarcate) {
            this.modeleIncarcate = modeleIncarcate;
        }

        public int getVersiuneUrgenta() {
            return versiuneUrgenta;
        }

        public void setVersiuneUrgenta(int versiuneUrgenta) {
            this.versiuneUrgenta = versiuneUrgenta;
        }
    }
}
