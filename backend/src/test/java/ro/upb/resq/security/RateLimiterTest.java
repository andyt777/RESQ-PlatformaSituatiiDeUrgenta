package ro.upb.resq.security;

import org.junit.jupiter.api.Test;
import ro.upb.resq.config.ProtectieProperties;
import ro.upb.resq.exception.PreaMulteCereriException;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RateLimiterTest {

    /** Ceas pe care testul îl poate da înainte, fără să aștepte. */
    static final class CeasManual extends Clock {
        private Instant acum = Instant.parse("2026-11-28T12:00:00Z");

        void avanseaza(Duration durata) {
            acum = acum.plus(durata);
        }

        @Override
        public Instant instant() {
            return acum;
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }
    }

    private final CeasManual ceas = new CeasManual();
    private final RateLimiter limiter = new RateLimiter(new ProtectieProperties(true, Duration.ofMinutes(10),
            5, 60, 30, 10, true, Duration.ofMinutes(5)), ceas, null);

    @Test
    void permiteExactLimitaApoiRefuza() {
        for (int i = 0; i < 5; i++) {
            assertThat(limiter.permite("cereri:1.2.3.4", 5)).isTrue();
        }
        assertThat(limiter.permite("cereri:1.2.3.4", 5)).isFalse();
    }

    @Test
    void adreseleIpSeNumaraSeparat() {
        for (int i = 0; i < 5; i++) {
            limiter.permite("cereri:1.1.1.1", 5);
        }

        assertThat(limiter.permite("cereri:1.1.1.1", 5)).isFalse();
        assertThat(limiter.permite("cereri:2.2.2.2", 5)).isTrue();
    }

    @Test
    void dupaFereastraCererileVechiExpiraSiSePoateDinNou() {
        for (int i = 0; i < 5; i++) {
            limiter.permite("cereri:1.2.3.4", 5);
        }
        ceas.avanseaza(Duration.ofMinutes(10).plusSeconds(1));

        assertThat(limiter.permite("cereri:1.2.3.4", 5)).isTrue();
    }

    @Test
    void fereastraEsteGlisantaNuFixa() {
        limiter.permite("k", 2);              // t = 0
        ceas.avanseaza(Duration.ofMinutes(6));
        limiter.permite("k", 2);              // t = 6 min
        ceas.avanseaza(Duration.ofMinutes(5)); // t = 11 min: prima a expirat, a doua nu

        assertThat(limiter.permite("k", 2)).isTrue();
        assertThat(limiter.permite("k", 2)).isFalse();
    }

    @Test
    void cerereaRefuzataNuSeNumara() {
        limiter.permite("k", 1);
        limiter.permite("k", 1); // refuzată
        ceas.avanseaza(Duration.ofMinutes(10).plusSeconds(1));

        assertThat(limiter.permite("k", 1)).isTrue();
    }

    @Test
    void curatareaEliminaCheileFaraCereriRecente() {
        limiter.permite("vechi", 5);
        ceas.avanseaza(Duration.ofMinutes(11));
        limiter.permite("nou", 5);

        limiter.curata();

        assertThat(limiter.numarChei()).isEqualTo(1);
    }

    @Test
    void limitaPeUtilizatorSeNumaraPeContNuPeIp() {
        for (int i = 0; i < RateLimiter.LIMITA_SINCRONIZARE; i++) {
            limiter.verificaUtilizator("sincronizare", 7L, RateLimiter.LIMITA_SINCRONIZARE);
        }

        assertThatThrownBy(() -> limiter.verificaUtilizator("sincronizare", 7L, RateLimiter.LIMITA_SINCRONIZARE))
                .isInstanceOf(PreaMulteCereriException.class);
        assertThatCode(() -> limiter.verificaUtilizator("sincronizare", 8L, RateLimiter.LIMITA_SINCRONIZARE))
                .doesNotThrowAnyException();
    }

    @Test
    void limitaPeUtilizatorRespectaComutatorulGeneral() {
        RateLimiter oprit = new RateLimiter(new ProtectieProperties(false, Duration.ofMinutes(10),
                5, 60, 30, 10, true, Duration.ofMinutes(5)), ceas, null);

        for (int i = 0; i < RateLimiter.LIMITA_SINCRONIZARE + 5; i++) {
            oprit.verificaUtilizator("sincronizare", 7L, RateLimiter.LIMITA_SINCRONIZARE);
        }
        assertThat(oprit.numarChei()).isZero();
    }
}
