package ro.upb.resq.service;

import org.junit.jupiter.api.Test;
import ro.upb.resq.config.ProtectieProperties;
import ro.upb.resq.exception.CaptchaInvalidException;
import ro.upb.resq.model.dto.CaptchaDto;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CaptchaServiceTest {

    private static final Pattern INTREBARE = Pattern.compile("^(\\d+) ([+-]) (\\d+) = \\?$");

    private static final class CeasManual extends Clock {
        private Instant acum = Instant.parse("2026-11-28T12:00:00Z");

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

    private CaptchaService service(boolean activ) {
        return new CaptchaService(new ProtectieProperties(true, Duration.ofMinutes(10), 5, 60, 30, 10,
                activ, Duration.ofMinutes(5)), ceas);
    }

    /** Calculează răspunsul corect din textul întrebării, ca un om. */
    private static int rezolva(CaptchaDto captcha) {
        Matcher m = INTREBARE.matcher(captcha.getIntrebare());
        assertThat(m.matches()).as("format întrebare: " + captcha.getIntrebare()).isTrue();
        int a = Integer.parseInt(m.group(1));
        int b = Integer.parseInt(m.group(3));
        return m.group(2).equals("+") ? a + b : a - b;
    }

    @Test
    void raspunsulCorectEsteAcceptat() {
        CaptchaService service = service(true);
        CaptchaDto captcha = service.genereaza();

        assertThatCode(() -> service.verifica(captcha.getId(), rezolva(captcha))).doesNotThrowAnyException();
    }

    @Test
    void rezultatulNuEsteNiciodataNegativ() {
        CaptchaService service = service(true);
        for (int i = 0; i < 200; i++) {
            assertThat(rezolva(service.genereaza())).isNotNegative();
        }
    }

    @Test
    void raspunsulGresitEsteRespins() {
        CaptchaService service = service(true);
        CaptchaDto captcha = service.genereaza();

        assertThatThrownBy(() -> service.verifica(captcha.getId(), rezolva(captcha) + 1))
                .isInstanceOf(CaptchaInvalidException.class);
    }

    @Test
    void captchaulSePoateFolosiOSinguraData() {
        CaptchaService service = service(true);
        CaptchaDto captcha = service.genereaza();
        int raspuns = rezolva(captcha);
        service.verifica(captcha.getId(), raspuns);

        assertThatThrownBy(() -> service.verifica(captcha.getId(), raspuns))
                .isInstanceOf(CaptchaInvalidException.class);
    }

    @Test
    void dupaUnRaspunsGresitNuSeMaiPoateIncercaDinNou() {
        CaptchaService service = service(true);
        CaptchaDto captcha = service.genereaza();
        assertThatThrownBy(() -> service.verifica(captcha.getId(), -1)).isInstanceOf(CaptchaInvalidException.class);

        assertThatThrownBy(() -> service.verifica(captcha.getId(), rezolva(captcha)))
                .isInstanceOf(CaptchaInvalidException.class);
    }

    @Test
    void captchaulExpiraDupa5Minute() {
        CaptchaService service = service(true);
        CaptchaDto captcha = service.genereaza();
        ceas.acum = ceas.acum.plus(Duration.ofMinutes(5).plusSeconds(1));

        assertThatThrownBy(() -> service.verifica(captcha.getId(), rezolva(captcha)))
                .isInstanceOf(CaptchaInvalidException.class);
    }

    @Test
    void idNecunoscutSauLipsaEsteRespins() {
        CaptchaService service = service(true);

        assertThatThrownBy(() -> service.verifica("necunoscut", 3)).isInstanceOf(CaptchaInvalidException.class);
        assertThatThrownBy(() -> service.verifica(null, null)).isInstanceOf(CaptchaInvalidException.class);
    }

    @Test
    void inProfilulDemoVerificareaEsteOprita() {
        assertThatCode(() -> service(false).verifica(null, null)).doesNotThrowAnyException();
    }

    @Test
    void curatareaStergeIntrebarileExpirate() {
        CaptchaService service = service(true);
        service.genereaza();
        service.genereaza();
        ceas.acum = ceas.acum.plus(Duration.ofMinutes(6));

        service.curata();

        assertThat(service.numarActive()).isZero();
    }
}
