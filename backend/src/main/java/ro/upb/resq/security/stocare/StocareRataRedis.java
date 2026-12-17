package ro.upb.resq.security.stocare;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

/**
 * A doua implementare a {@link StocareRata}, pe Redis (ZSET cu fereastră glisantă distribuită),
 * activată cu {@code resq.stocare=redis} pentru instanțe multiple de backend.
 */
@Component
@ConditionalOnProperty(name = "resq.stocare", havingValue = "redis")
public class StocareRataRedis implements StocareRata {

    private static final String PREFIX = "resq:rate:";
    private final StringRedisTemplate redis;

    public StocareRataRedis(StringRedisTemplate redis) {
        this.redis = redis;
    }

    @Override
    public boolean permite(String cheie, int limita, Duration fereastra, Instant acum) {
        String key = PREFIX + cheie;
        long acumMs = acum.toEpochMilli();
        long pragMs = acum.minus(fereastra).toEpochMilli();
        var zset = redis.opsForZSet();
        zset.removeRangeByScore(key, 0, pragMs);
        Long curent = zset.zCard(key);
        if (curent != null && curent >= limita) {
            return false;
        }
        zset.add(key, acumMs + ":" + UUID.randomUUID(), acumMs);
        redis.expire(key, fereastra.plusSeconds(5));
        return true;
    }

    @Override
    public void curata(Duration fereastra, Instant acum) {
        // Expirarea automată TTL din Redis gestionează curățenia.
    }

    @Override
    public String numeImplementare() {
        return "REDIS";
    }
}
