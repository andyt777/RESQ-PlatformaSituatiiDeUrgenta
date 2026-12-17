package ro.upb.resq.ml;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import ro.upb.resq.model.enums.NivelUrgenta;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * Client HTTP către serviciul ML separat (SPEC 8.8).
 * Predicțiile folosesc timeout scurt (conectare 500 ms, răspuns 2 s); reantrenarea are un client
 * separat cu timeout lung. La orice eroare (rețea, 5xx, 503 „model neîncărcat”) se scrie un warning
 * în log și se întoarce „fără rezultat”: ML indisponibil nu blochează niciodată aplicația.
 */
@Component
public class MlClient {

    private static final Logger log = LoggerFactory.getLogger(MlClient.class);

    /** Antetul cu secretul intern partajat cu serviciul ML. */
    public static final String ANTET_TOKEN = "X-Internal-Token";

    private static final ParameterizedTypeReference<Map<String, Object>> TIP_MAP =
            new ParameterizedTypeReference<>() {};

    private final MlProperties config;
    private final RestClient restClient;
    private final RestClient restClientReantrenare;

    public MlClient(MlProperties config) {
        this.config = config;
        this.restClient = construiesteClient(config, config.readTimeout());
        this.restClientReantrenare = construiesteClient(config, config.reantrenareTimeout());
    }

    private static RestClient construiesteClient(MlProperties config, Duration readTimeout) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(milisecunde(config.connectTimeout()));
        factory.setReadTimeout(milisecunde(readTimeout));
        RestClient.Builder builder = RestClient.builder()
                .baseUrl(config.baseUrl())
                .requestFactory(factory)
                .requestInterceptor((req, body, exec) -> {
                    String cid = MDC.get(ro.upb.resq.security.CorelareFiltru.CHEIE_MDC);
                    if (cid != null && !cid.isBlank()) {
                        req.getHeaders().set(ro.upb.resq.security.CorelareFiltru.ANTET_CORELARE, cid);
                    }
                    return exec.execute(req, body);
                });
        if (config.areToken()) {
            builder.defaultHeader(ANTET_TOKEN, config.token());
        }
        return builder.build();
    }

    private static int milisecunde(Duration durata) {
        return (int) Math.min(Integer.MAX_VALUE, Math.max(100, durata.toMillis()));
    }

    /** Clasificarea urgenței din descrierea cererii (POST /predict/urgenta). */
    public Optional<PredictieUrgentaDto> clasificaUrgenta(String descriere) {
        return apel("/predict/urgenta", () -> restClient.post()
                .uri("/predict/urgenta")
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("descriere", descriere))
                .retrieve()
                .body(PredictieUrgentaDto.class));
    }

    /** Estimarea timpului de rezolvare în minute (POST /predict/timp-rezolvare). */
    public Optional<PredictieTimpDto> estimeazaTimp(NivelUrgenta nivelUrgenta, String judetCod,
                                                    int nrPersoane, boolean areRaniti, int oraDinZi,
                                                    long cereriActiveJudet, long voluntariDisponibiliJudet) {
        Map<String, Object> corp = new LinkedHashMap<>();
        corp.put("nivelUrgenta", nivelUrgenta.name());
        corp.put("judetCod", judetCod);
        corp.put("nrPersoane", nrPersoane);
        corp.put("areRaniti", areRaniti);
        corp.put("oraDinZi", oraDinZi);
        corp.put("cereriActiveJudet", cereriActiveJudet);
        corp.put("voluntariDisponibiliJudet", voluntariDisponibiliJudet);
        return apel("/predict/timp-rezolvare", () -> restClient.post()
                .uri("/predict/timp-rezolvare")
                .contentType(MediaType.APPLICATION_JSON)
                .body(corp)
                .retrieve()
                .body(PredictieTimpDto.class));
    }

    /** Prognoza consumului de stoc în lot (POST /predict/stoc). */
    public List<PredictieStocRezultatDto> prognozeazaStocuri(List<Map<String, Object>> stocuri) {
        if (stocuri == null || stocuri.isEmpty()) {
            return List.of();
        }
        return apel("/predict/stoc", () -> restClient.post()
                .uri("/predict/stoc")
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("stocuri", stocuri))
                .retrieve()
                .body(PredictieStocWrapper.class))
                .map(PredictieStocWrapper::getPrognoze)
                .orElse(List.of());
    }

    /** Detectarea cererilor duplicate dintr-un județ (POST /detect/duplicate). */
    public List<GrupDuplicatMlDto> detecteazaDuplicate(List<Map<String, Object>> cereri) {
        if (cereri == null || cereri.size() < 2) {
            return List.of();
        }
        return apel("/detect/duplicate", () -> restClient.post()
                .uri("/detect/duplicate")
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("cereri", cereri))
                .retrieve()
                .body(DetectieDuplicateWrapper.class))
                .map(DetectieDuplicateWrapper::getGrupuri)
                .orElse(List.of());
    }

    /**
     * Reantrenarea modelului de urgență (POST /retrain/urgenta), pe clientul cu timeout lung.
     * Fiecare corectură are {@code id}, {@code descriere} și {@code nivelCorectat}; id-ul permite
     * serviciului ML să ignore corecturile primite deja (reîncercare idempotentă).
     */
    public Optional<ReantrenareRezultatDto> reantreneazaUrgenta(List<Map<String, Object>> corecturi) {
        return apel("/retrain/urgenta", () -> restClientReantrenare.post()
                .uri("/retrain/urgenta")
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("corecturi", corecturi, "pondereCorecturi", 3.0))
                .retrieve()
                .body(ReantrenareRezultatDto.class));
    }

    /** Raportul de metrici al modelelor (GET /metrici). */
    public Optional<Map<String, Object>> metrici() {
        return apel("/metrici", () -> restClient.get()
                .uri("/metrici")
                .retrieve()
                .body(TIP_MAP));
    }

    /**
     * Verificarea stării serviciului ML (GET /health). „degraded” (un model nu s-a încărcat)
     * înseamnă serviciu pornit, dar cu funcții lipsă: îl raportăm ca disponibil, cu statusul primit.
     */
    public MlHealthDto health() {
        return apel("/health", () -> restClient.get()
                .uri("/health")
                .retrieve()
                .body(HealthWrapper.class))
                .filter(h -> "ok".equalsIgnoreCase(h.getStatus()) || "degraded".equalsIgnoreCase(h.getStatus()))
                .map(h -> MlHealthDto.activ(h.getStatus().toLowerCase(java.util.Locale.ROOT), h.isModeleIncarcate(),
                        h.getVersiuneUrgenta() == null ? 0 : h.getVersiuneUrgenta()))
                .orElseGet(MlHealthDto::indisponibil);
    }

    /**
     * Execută un apel către ML doar dacă integrarea e activă. Orice excepție (timeout, conexiune
     * refuzată, 4xx/5xx, inclusiv 503 când modelul lipsește) devine Optional.empty() + warning.
     */
    private <T> Optional<T> apel(String endpoint, Supplier<T> cerere) {
        if (!config.activ()) {
            return Optional.empty();
        }
        try {
            return Optional.ofNullable(cerere.get());
        } catch (RestClientResponseException ex) {
            if (ex.getStatusCode().value() == HttpStatus.SERVICE_UNAVAILABLE.value()) {
                log.warn("Serviciul ML a răspuns 503 la {} (model neîncărcat); continuăm fără ML.", endpoint);
            } else {
                log.warn("Serviciul ML a răspuns {} la {}; continuăm fără ML.", ex.getStatusCode().value(), endpoint);
            }
            return Optional.empty();
        } catch (RuntimeException ex) {
            log.warn("Serviciul ML indisponibil la {}: {}", endpoint, ex.getMessage());
            return Optional.empty();
        }
    }

    // ---- Wrapper-e interne pentru deserializarea răspunsurilor JSON ----

    static class PredictieStocWrapper {
        private List<PredictieStocRezultatDto> prognoze = new ArrayList<>();

        public List<PredictieStocRezultatDto> getPrognoze() {
            return prognoze;
        }

        public void setPrognoze(List<PredictieStocRezultatDto> prognoze) {
            this.prognoze = prognoze == null ? new ArrayList<>() : prognoze;
        }
    }

    static class DetectieDuplicateWrapper {
        private List<GrupDuplicatMlDto> grupuri = new ArrayList<>();

        public List<GrupDuplicatMlDto> getGrupuri() {
            return grupuri;
        }

        public void setGrupuri(List<GrupDuplicatMlDto> grupuri) {
            this.grupuri = grupuri == null ? new ArrayList<>() : grupuri;
        }
    }

    static class HealthWrapper {
        private String status;
        private boolean modeleIncarcate;
        private Integer versiuneUrgenta;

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

        public Integer getVersiuneUrgenta() {
            return versiuneUrgenta;
        }

        public void setVersiuneUrgenta(Integer versiuneUrgenta) {
            this.versiuneUrgenta = versiuneUrgenta;
        }
    }
}
