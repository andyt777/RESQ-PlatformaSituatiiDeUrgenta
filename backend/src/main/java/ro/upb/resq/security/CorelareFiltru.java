package ro.upb.resq.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.UUID;

/**
 * Filtru de observabilitate (Etapa 7): citește sau generează {@code X-Correlation-Id},
 * îl pune în MDC pentru logurile structurate JSON și îl returnează în antetul răspunsului.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class CorelareFiltru extends OncePerRequestFilter {

    public static final String ANTET_CORELARE = "X-Correlation-Id";
    public static final String CHEIE_MDC = "correlationId";

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String primit = request.getHeader(ANTET_CORELARE);
        String cid = (primit != null && primit.matches("[A-Za-z0-9\\-_]{8,64}"))
                ? primit
                : UUID.randomUUID().toString();
        MDC.put(CHEIE_MDC, cid);
        response.setHeader(ANTET_CORELARE, cid);
        try {
            chain.doFilter(request, response);
        } finally {
            MDC.remove(CHEIE_MDC);
        }
    }
}
