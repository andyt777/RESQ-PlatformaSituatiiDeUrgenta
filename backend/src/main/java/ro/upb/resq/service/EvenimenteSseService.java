package ro.upb.resq.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;

/**
 * Flux de evenimente în timp real prin Server-Sent Events ({@link SseEmitter}) livrat pe virtual threads
 * (IMPLEMENTARE.md — Etapa 3). Respectă izolarea pe județe a fiecărui coordonator conectat.
 */
@Service
public class EvenimenteSseService {

    private static final Logger log = LoggerFactory.getLogger(EvenimenteSseService.class);
    /** Timeout SSE (30 minute); EventSource se reconectează automat din browser. */
    private static final long TIMEOUT_MS = 30L * 60L * 1000L;

    public record EvenimentSse(String tip, String judetCod, Long entitateId, String mesaj, String timestamp) {
    }

    private record Abonat(SseEmitter emitter, Set<String> judetePermise) {
    }

    private final List<Abonat> abonati = new CopyOnWriteArrayList<>();
    private final ExecutorService executorVirtual;

    public EvenimenteSseService(ExecutorService executorVirtual) {
        this.executorVirtual = executorVirtual;
    }

    /** Înregistrează un abonat SSE pentru județele sale permise ({@code null} = ADMIN, acces global). */
    public SseEmitter aboneaza(Set<String> judetePermise) {
        SseEmitter emitter = new SseEmitter(TIMEOUT_MS);
        Abonat abonat = new Abonat(emitter, judetePermise);
        abonati.add(abonat);

        Runnable curata = () -> abonati.remove(abonat);
        emitter.onCompletion(curata);
        emitter.onTimeout(curata);
        emitter.onError(ex -> curata.run());

        executorVirtual.submit(() -> {
            try {
                emitter.send(SseEmitter.event()
                        .name("CONECTAT")
                        .data(Map.of("status", "ok", "timestamp", Instant.now().toString())));
            } catch (IOException ex) {
                abonati.remove(abonat);
            }
        });
        return emitter;
    }

    /**
     * Publică un eveniment operațional către toți abonații autorizați pentru județul respectiv,
     * asincron pe virtual threads (nu blochează tranzacția sau firul HTTP al apelantului).
     */
    public void publica(String tip, String judetCod, Long entitateId, String mesaj) {
        if (abonati.isEmpty()) {
            return;
        }
        EvenimentSse eveniment = new EvenimentSse(tip, judetCod, entitateId, mesaj, Instant.now().toString());
        for (Abonat abonat : abonati) {
            if (judetCod != null && !ScopingJudetService.permiteCod(abonat.judetePermise(), judetCod)) {
                continue;
            }
            executorVirtual.submit(() -> {
                try {
                    abonat.emitter().send(SseEmitter.event().name(tip).data(eveniment));
                } catch (IOException | IllegalStateException ex) {
                    abonati.remove(abonat);
                    log.debug("Abonat SSE deconectat: {}", ex.getMessage());
                }
            });
        }
    }

    public int numarAbonatiActivi() {
        return abonati.size();
    }
}
