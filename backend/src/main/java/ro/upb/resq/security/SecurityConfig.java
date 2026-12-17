package ro.upb.resq.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.servlet.HandlerExceptionResolver;
import ro.upb.resq.config.ProtectieProperties;
import ro.upb.resq.model.dto.EroareDto;
import ro.upb.resq.repository.UtilizatorRepository;
import ro.upb.resq.security.stocare.StocareRata;

import java.io.IOException;
import java.time.Clock;
import java.util.List;

/**
 * Securitate stateless cu JWT. Regulile pe URL separă doar public / autentificat;
 * rolurile se verifică pe fiecare endpoint cu @PreAuthorize (SPEC 6.11).
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    private static final String[] RUTE_PUBLICE_GET = {
            "/api/captcha", "/api/judete", "/api/resurse", "/api/cereri/RQ-*", "/api/cereri/rq-*",
            "/api/grivei/sfaturi", "/api/grivei/rucsac",
            "/api/facilitati", "/api/siguranta", "/api/anunturi", "/api/nevoi-publice", "/api/meteo/avertizari",
            "/actuator/health", "/actuator/health/**", "/actuator/info"};
    /** Documentația API: publică doar cât timp springdoc e pornit (oprit în profilul prod). */
    private static final String[] RUTE_DOCUMENTATIE = {"/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**"};
    private static final String[] RUTE_PUBLICE_POST = {
            "/api/auth/login", "/api/auth/refresh", "/api/cereri", "/api/ai/extrage-cerere",
            "/api/grivei/context", "/api/grivei/intreaba", "/api/inscrieri-voluntari",
            "/api/siguranta", "/api/vulnerabili", "/api/donatii/oferte", "/api/donatii/promisiuni",
            "/api/telemetrie/erori-client"};

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http, JwtUtil jwtUtil, RateLimiter rateLimiter,
                                                   UtilizatorRepository utilizatori, ObjectMapper json,
                                                   @Value("${springdoc.api-docs.enabled:true}") boolean documentatieActiva,
                                                   @Value("${resq.security.https-obligatoriu:false}") boolean httpsObligatoriu)
            throws Exception {
        http
                // Fără cookie-uri de sesiune; refresh cookie folosește SameSite=Strict + CSRF double-submit.
                .csrf(AbstractHttpConfigurer::disable)
                .cors(cors -> { })
                .httpBasic(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .headers(h -> {
                    h.frameOptions(f -> f.deny());
                    h.httpStrictTransportSecurity(hsts -> hsts
                            .includeSubDomains(true)
                            .maxAgeInSeconds(31_536_000)
                            .requestMatcher(req -> httpsObligatoriu || req.isSecure()));
                })
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(reguli -> {
                    if (documentatieActiva) {
                        reguli.requestMatchers(HttpMethod.GET, RUTE_DOCUMENTATIE).permitAll();
                    }
                    reguli.requestMatchers(HttpMethod.GET, RUTE_PUBLICE_GET).permitAll()
                            .requestMatchers(HttpMethod.POST, RUTE_PUBLICE_POST).permitAll()
                            .requestMatchers("/actuator/**").hasRole("ADMIN")
                            .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                            .requestMatchers("/error").permitAll()
                            .anyRequest().authenticated();
                })
                .exceptionHandling(erori -> erori
                        .authenticationEntryPoint((cerere, raspuns, ex) -> scrieEroare(raspuns, json,
                                HttpServletResponse.SC_UNAUTHORIZED, "Neautentificat",
                                "Autentificare necesară sau token invalid."))
                        .accessDeniedHandler((cerere, raspuns, ex) -> scrieEroare(raspuns, json,
                                HttpServletResponse.SC_FORBIDDEN, "AccesInterzis",
                                "Rolul tău nu are acces la această operație.")))
                .addFilterBefore(rateLimiter, UsernamePasswordAuthenticationFilter.class)
                .addFilterBefore(new JwtFiltru(jwtUtil, utilizatori), UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }

    @Bean
    public RateLimiter rateLimiter(ProtectieProperties config, Clock clock,
                                   @Qualifier("handlerExceptionResolver") HandlerExceptionResolver resolver,
                                   StocareRata stocareRata) {
        return new RateLimiter(config, clock, resolver, stocareRata);
    }

    /** RateLimiter rulează în lanțul Spring Security; nu îl înregistrăm a doua oară ca filtru servlet. */
    @Bean
    public FilterRegistrationBean<RateLimiter> rateLimiterInregistrare(RateLimiter rateLimiter) {
        FilterRegistrationBean<RateLimiter> inregistrare = new FilterRegistrationBean<>(rateLimiter);
        inregistrare.setEnabled(false);
        return inregistrare;
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource(@Value("${resq.cors.origini}") List<String> origini) {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(origini);
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("Authorization", "Content-Type", "Idempotency-Key",
                "Accept-Language", "X-Correlation-Id", "X-Resq-Csrf"));
        config.setExposedHeaders(List.of("Content-Disposition", "X-Correlation-Id"));
        config.setAllowCredentials(true);
        UrlBasedCorsConfigurationSource sursa = new UrlBasedCorsConfigurationSource();
        sursa.registerCorsConfiguration("/api/**", config);
        return sursa;
    }

    private static void scrieEroare(HttpServletResponse raspuns, ObjectMapper json, int status,
                                    String cod, String mesaj) throws IOException {
        raspuns.setStatus(status);
        raspuns.setContentType(MediaType.APPLICATION_JSON_VALUE);
        raspuns.setCharacterEncoding("UTF-8");
        json.writeValue(raspuns.getOutputStream(), new EroareDto(cod, mesaj));
    }
}
