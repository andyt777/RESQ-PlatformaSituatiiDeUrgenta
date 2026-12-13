package ro.upb.resq.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpMethod;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.HandlerExceptionResolver;
import org.springframework.web.util.UrlPathHelper;
import ro.upb.resq.config.ProtectieProperties;
import ro.upb.resq.exception.PreaMulteCereriException;

import java.io.IOException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Limită de rată proprie, fără bibliotecă (SPEC 6.11): „fereastră glisantă” pe IP.
 * Pentru fiecare cheie (regulă + IP) se păstrează marcajele de timp ale cererilor recente
 * într-un Deque; marcajele mai vechi decât fereastra se elimină de la începutul cozii.
 */
public class RateLimiter extends OncePerRequestFilter {

    /**
     * O regulă: ce cereri numără și câte permite într-o fereastră.
     * exacta=true: calea trebuie să fie identică (ex. POST /api/cereri, nu și /api/cereri/5/alocare).
     */
    record Regula(String nume, HttpMethod metoda, String cale, boolean exacta, int limita) {

        boolean seAplica(HttpServletRequest request) {
            String uri = caleCanonica(request);
            return metoda.matches(request.getMethod()) && (exacta ? uri.equals(cale) : uri.startsWith(cale));
        }
    }

    /**
     * Calea DECODATĂ, așa cum o vede rutarea Spring. getRequestURI() e brută: „/api/auth/log%69n”
     * ar ajunge la login, dar n-ar fi recunoscută de reguli și ar ocoli limita.
     */
    static String caleCanonica(HttpServletRequest request) {
        return UrlPathHelper.defaultInstance.getPathWithinApplication(request);
    }

    /** Sincronizări offline permise pe utilizator în fereastră (cheia e id-ul contului, nu IP-ul). */
    public static final int LIMITA_SINCRONIZARE = 30;

    private final Map<String, Deque<Instant>> marcaje = new ConcurrentHashMap<>();
    private final List<Regula> reguli;
    private final Duration fereastra;
    private final boolean activ;
    private final Clock clock;
    private final HandlerExceptionResolver resolver;

    public RateLimiter(ProtectieProperties config, Clock clock, HandlerExceptionResolver resolver) {
        this.activ = config.limitaActiva();
        this.fereastra = config.fereastra();
        this.clock = clock;
        this.resolver = resolver;
        this.reguli = List.of(
                new Regula("cereri", HttpMethod.POST, "/api/cereri", true, config.limitaCereri()),
                new Regula("urmarire", HttpMethod.GET, "/api/cereri/RQ-", false, config.limitaUrmarire()),
                new Regula("urmarire", HttpMethod.GET, "/api/cereri/rq-", false, config.limitaUrmarire()),
                new Regula("captcha", HttpMethod.GET, "/api/captcha", true, config.limitaCaptcha()),
                new Regula("login", HttpMethod.POST, "/api/auth/login", true, config.limitaLogin()));
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !activ || reguli.stream().noneMatch(r -> r.seAplica(request));
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Regula regula = reguli.stream().filter(r -> r.seAplica(request)).findFirst().orElseThrow();
        if (!permite(regula.nume() + ":" + request.getRemoteAddr(), regula.limita())) {
            // Excepția trece prin GlobalExceptionHandler, ca orice altă eroare → 429 cu corpul standard.
            resolver.resolveException(request, response, null,
                    new PreaMulteCereriException("Prea multe cereri de pe această adresă. Încearcă din nou peste câteva minute."));
            return;
        }
        chain.doFilter(request, response);
    }

    /**
     * Limită pe utilizatorul autentificat, apelată din controller (filtrul rulează înainte de JwtFiltru,
     * deci aici identitatea nu e încă cunoscută). Respectă comutatorul general limitaActiva.
     */
    public void verificaUtilizator(String regula, Long utilizatorId, int limita) {
        if (activ && !permite(regula + ":utilizator:" + utilizatorId, limita)) {
            throw new PreaMulteCereriException("Prea multe cereri din acest cont. Încearcă din nou peste câteva minute.");
        }
    }

    /**
     * Înregistrează o cerere pentru cheie și spune dacă se încadrează în limită.
     * compute() face citirea, curățarea și adăugarea atomic pentru aceeași cheie.
     */
    public boolean permite(String cheie, int limita) {
        Instant acum = clock.instant();
        boolean[] permis = {false};
        marcaje.compute(cheie, (k, coada) -> {
            Deque<Instant> recente = coada == null ? new ArrayDeque<>() : coada;
            eliminaExpirate(recente, acum);
            if (recente.size() < limita) {
                recente.addLast(acum);
                permis[0] = true;
            }
            return recente;
        });
        return permis[0];
    }

    /** Cele mai vechi marcaje sunt la începutul cozii, deci ne oprim la primul încă valid. */
    private void eliminaExpirate(Deque<Instant> recente, Instant acum) {
        Instant limitaFereastra = acum.minus(fereastra);
        while (!recente.isEmpty() && !recente.peekFirst().isAfter(limitaFereastra)) {
            recente.pollFirst();
        }
    }

    /** Curățenie periodică: IP-urile fără cereri recente nu mai ocupă memorie. */
    @Scheduled(fixedDelayString = "PT5M")
    public void curata() {
        Instant acum = clock.instant();
        for (String cheie : marcaje.keySet()) {
            marcaje.computeIfPresent(cheie, (k, recente) -> {
                eliminaExpirate(recente, acum);
                return recente.isEmpty() ? null : recente;
            });
        }
    }

    int numarChei() {
        return marcaje.size();
    }
}
