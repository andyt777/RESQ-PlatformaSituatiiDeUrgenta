package ro.upb.resq.security.stocare;

import java.time.Duration;
import java.time.Instant;

/**
 * Interfață comună pentru stocarea limitelor de rată cu două implementări interschimbabile:
 * în memorie ({@link StocareRataMemorie}, implicit pentru dev/test) și pe Redis ({@link StocareRataRedis},
 * pentru mai multe instanțe de backend — IMPLEMENTARE.md Etapa 7).
 */
public interface StocareRata {

    boolean permite(String cheie, int limita, Duration fereastra, Instant acum);

    void curata(Duration fereastra, Instant acum);

    default int numarChei() {
        return 0;
    }

    String numeImplementare();
}
