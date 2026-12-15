package ro.upb.resq.config;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.context.MessageSource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.support.ResourceBundleMessageSource;
import org.springframework.web.servlet.LocaleResolver;
import org.springframework.web.servlet.i18n.AcceptHeaderLocaleResolver;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;

/**
 * Configurare i18n pe server (IMPLEMENTARE.md — Etapa 1): mesajele de eroare publice
 * sunt localizate în RO (implicit), EN, UK/UA și HU pe baza header-ului Accept-Language.
 */
@Configuration
public class I18nConfig {

    private static final Locale RO = Locale.forLanguageTag("ro");
    private static final Locale EN = Locale.forLanguageTag("en");
    private static final Locale UK = Locale.forLanguageTag("uk");
    private static final Locale HU = Locale.forLanguageTag("hu");

    @Bean
    public MessageSource messageSource() {
        ResourceBundleMessageSource sursa = new ResourceBundleMessageSource();
        sursa.setBasename("i18n/messages");
        sursa.setDefaultEncoding(StandardCharsets.UTF_8.name());
        sursa.setFallbackToSystemLocale(false);
        sursa.setUseCodeAsDefaultMessage(false);
        return sursa;
    }

    @Bean
    public LocaleResolver localeResolver() {
        AcceptHeaderLocaleResolver resolver = new AcceptHeaderLocaleResolver() {
            @Override
            public Locale resolveLocale(HttpServletRequest request) {
                String header = request.getHeader("Accept-Language");
                if (header != null && header.toLowerCase(Locale.ROOT).startsWith("ua")) {
                    return UK;
                }
                return super.resolveLocale(request);
            }
        };
        resolver.setDefaultLocale(RO);
        resolver.setSupportedLocales(List.of(RO, EN, UK, HU));
        return resolver;
    }
}
