package ro.upb.resq.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;
import ro.upb.resq.repository.UtilizatorRepository;

import java.io.IOException;
import java.util.List;
import java.util.Optional;

/**
 * Citește „Authorization: Bearer &lt;token&gt;”. Un token valid autentifică cererea;
 * un token lipsă sau invalid lasă cererea neautentificată, iar Spring Security
 * răspunde 401 doar dacă endpoint-ul nu e public.
 *
 * Tokenul singur nu ajunge: contul trebuie să existe încă, să aibă același rol și aceeași
 * versiune de token. Astfel, un utilizator retrogradat, șters sau cu parola schimbată pierde
 * accesul imediat, nu după expirarea tokenului.
 */
public class JwtFiltru extends OncePerRequestFilter {

    private static final String PREFIX = "Bearer ";

    private final JwtUtil jwtUtil;
    private final UtilizatorRepository utilizatori;

    public JwtFiltru(JwtUtil jwtUtil, UtilizatorRepository utilizatori) {
        this.jwtUtil = jwtUtil;
        this.utilizatori = utilizatori;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String token = null;
        String antet = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (antet != null && antet.startsWith(PREFIX)) {
            token = antet.substring(PREFIX.length()).trim();
        } else if ("/api/evenimente/stream".equals(request.getRequestURI())) {
            // EventSource nativ din browser nu permite antet Authorization custom; acceptăm ?token= doar pe SSE.
            String param = request.getParameter("token");
            if (param != null && !param.isBlank()) {
                token = param.trim();
            }
        }
        if (token != null) {
            jwtUtil.valideaza(token)
                    .flatMap(this::confirmatInBaza)
                    .ifPresent(utilizator -> {
                        var autentificare = new UsernamePasswordAuthenticationToken(
                                utilizator, null, List.of(new SimpleGrantedAuthority(utilizator.autoritate())));
                        SecurityContextHolder.getContext().setAuthentication(autentificare);
                    });
        }
        chain.doFilter(request, response);
    }

    /** Contul există, are încă rolul din token, iar parola/rolul nu s-au schimbat de la emitere. */
    private Optional<UtilizatorAutentificat> confirmatInBaza(UtilizatorAutentificat dinToken) {
        return utilizatori.findById(dinToken.id())
                .filter(u -> u.getRol() == dinToken.rol())
                .filter(u -> u.getVersiuneToken() == dinToken.versiuneToken())
                .map(u -> dinToken);
    }
}
