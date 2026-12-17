package ro.upb.resq.security.stocare;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Implementare în memorie (fereastră glisantă cu ConcurrentHashMap + Deque). */
@Component
@ConditionalOnProperty(name = "resq.stocare", havingValue = "memorie", matchIfMissing = true)
public class StocareRataMemorie implements StocareRata {

    private final Map<String, Deque<Instant>> marcaje = new ConcurrentHashMap<>();

    @Override
    public boolean permite(String cheie, int limita, Duration fereastra, Instant acum) {
        boolean[] permis = {false};
        marcaje.compute(cheie, (k, coada) -> {
            Deque<Instant> recente = coada == null ? new ArrayDeque<>() : coada;
            eliminaExpirate(recente, fereastra, acum);
            if (recente.size() < limita) {
                recente.addLast(acum);
                permis[0] = true;
            }
            return recente;
        });
        return permis[0];
    }

    @Override
    public void curata(Duration fereastra, Instant acum) {
        for (String cheie : marcaje.keySet()) {
            marcaje.computeIfPresent(cheie, (k, recente) -> {
                eliminaExpirate(recente, fereastra, acum);
                return recente.isEmpty() ? null : recente;
            });
        }
    }

    @Override
    public int numarChei() {
        return marcaje.size();
    }

    @Override
    public String numeImplementare() {
        return "MEMORIE";
    }

    private void eliminaExpirate(Deque<Instant> recente, Duration fereastra, Instant acum) {
        Instant limitaFereastra = acum.minus(fereastra);
        while (!recente.isEmpty() && !recente.peekFirst().isAfter(limitaFereastra)) {
            recente.pollFirst();
        }
    }
}
