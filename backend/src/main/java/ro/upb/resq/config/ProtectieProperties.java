package ro.upb.resq.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;

/**
 * Protecția endpoint-urilor publice (prefix „resq.protectie”, SPEC 6.11).
 * În profilul demo limita și captcha-ul sunt dezactivate, pentru simulator.
 *
 * @param limitaActiva    limita de rată pe IP este pornită
 * @param fereastra       intervalul în care se numără cererile
 * @param limitaCereri    POST /api/cereri pe IP în fereastră
 * @param limitaUrmarire  GET /api/cereri/{cod} pe IP în fereastră
 * @param limitaCaptcha   GET /api/captcha pe IP în fereastră
 * @param limitaLogin     POST /api/auth/login pe IP în fereastră
 * @param captchaActiv    captcha-ul este verificat la POST /api/cereri
 * @param durataCaptcha   cât timp rămâne valid un captcha
 */
@ConfigurationProperties("resq.protectie")
public record ProtectieProperties(
        @DefaultValue("true") boolean limitaActiva,
        @DefaultValue("10m") Duration fereastra,
        @DefaultValue("5") int limitaCereri,
        @DefaultValue("60") int limitaUrmarire,
        @DefaultValue("30") int limitaCaptcha,
        @DefaultValue("10") int limitaLogin,
        @DefaultValue("true") boolean captchaActiv,
        @DefaultValue("5m") Duration durataCaptcha) {
}
