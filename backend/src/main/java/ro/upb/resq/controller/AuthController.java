package ro.upb.resq.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import ro.upb.resq.model.dto.CaptchaDto;
import ro.upb.resq.model.dto.JudetDto;
import ro.upb.resq.model.dto.LoginDto;
import ro.upb.resq.model.dto.LoginRequest;
import ro.upb.resq.model.dto.ResursaDto;
import ro.upb.resq.service.AuthService;
import ro.upb.resq.service.CaptchaService;
import ro.upb.resq.service.NomenclatorService;
import ro.upb.resq.service.RefreshTokenService;

import java.time.Duration;
import java.util.List;

/**
 * Endpoint-urile publice care nu țin de o cerere anume: login, captcha, liste pentru formular.
 * Excepție: logout cere autentificare (orice rol), prin regula generală din SecurityConfig.
 */
@RestController
@RequestMapping("/api")
@Tag(name = "Public", description = "Autentificare, captcha, județe și resurse")
public class AuthController {

    private final AuthService authService;
    private final CaptchaService captchaService;
    private final NomenclatorService nomenclator;
    private final RefreshTokenService refreshTokens;
    private final boolean cookieSecure;

    public AuthController(AuthService authService, CaptchaService captchaService,
                          NomenclatorService nomenclator, RefreshTokenService refreshTokens,
                          @Value("${resq.security.https-obligatoriu:false}") boolean cookieSecure) {
        this.authService = authService;
        this.captchaService = captchaService;
        this.nomenclator = nomenclator;
        this.refreshTokens = refreshTokens;
        this.cookieSecure = cookieSecure;
    }

    @PostMapping("/auth/login")
    @Operation(summary = "Autentificare: emite JWT + cookie HttpOnly de refresh (rotire automată)")
    public LoginDto login(@Valid @RequestBody LoginRequest cerere, HttpServletResponse response) {
        LoginDto sesiune = authService.login(cerere.getEmail(), cerere.getParola());
        String refreshBrut = refreshTokens.emitePentruUtilizatorId(sesiune.getId());
        seteazaCookieuriRefresh(response, refreshBrut, refreshTokens.genereazaCsrfToken());
        return sesiune;
    }

    @PostMapping("/auth/refresh")
    @Operation(summary = "Reînnoiește JWT-ul din cookie-ul HttpOnly de refresh (cu verificare CSRF double-submit)")
    public LoginDto refresh(HttpServletRequest request, HttpServletResponse response,
                            @RequestHeader(value = "X-Resq-Csrf", required = false) String csrfHeader) {
        String refreshCookie = citesteCookie(request, RefreshTokenService.NUME_COOKIE);
        String csrfCookie = citesteCookie(request, RefreshTokenService.NUME_COOKIE_CSRF);
        if (csrfCookie != null && !csrfCookie.isBlank() && !csrfCookie.equals(csrfHeader)) {
            throw new AccessDeniedException("Token CSRF invalid pentru reînnoirea sesiunii.");
        }
        RefreshTokenService.RezultatRefresh rez = refreshTokens.reinoieste(refreshCookie);
        seteazaCookieuriRefresh(response, rez.refreshTokenBrut(), rez.csrfToken());
        return rez.sesiune();
    }

    @PostMapping("/auth/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Deconectare: invalidează toate tokenurile JWT și revocă cookie-ul de refresh")
    public void logout(HttpServletResponse response) {
        authService.logout();
        stergeCookieuriRefresh(response);
    }

    private void seteazaCookieuriRefresh(HttpServletResponse response, String refreshBrut, String csrfToken) {
        ResponseCookie cookieRefresh = ResponseCookie.from(RefreshTokenService.NUME_COOKIE, refreshBrut)
                .httpOnly(true)
                .secure(cookieSecure)
                .sameSite("Strict")
                .path("/api/auth")
                .maxAge(Duration.ofDays(RefreshTokenService.ZILE_VALABILITATE))
                .build();
        ResponseCookie cookieCsrf = ResponseCookie.from(RefreshTokenService.NUME_COOKIE_CSRF, csrfToken)
                .httpOnly(false)
                .secure(cookieSecure)
                .sameSite("Strict")
                .path("/")
                .maxAge(Duration.ofDays(RefreshTokenService.ZILE_VALABILITATE))
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookieRefresh.toString());
        response.addHeader(HttpHeaders.SET_COOKIE, cookieCsrf.toString());
    }

    private void stergeCookieuriRefresh(HttpServletResponse response) {
        ResponseCookie clearRefresh = ResponseCookie.from(RefreshTokenService.NUME_COOKIE, "")
                .httpOnly(true).secure(cookieSecure).sameSite("Strict").path("/api/auth").maxAge(0).build();
        ResponseCookie clearCsrf = ResponseCookie.from(RefreshTokenService.NUME_COOKIE_CSRF, "")
                .httpOnly(false).secure(cookieSecure).sameSite("Strict").path("/").maxAge(0).build();
        response.addHeader(HttpHeaders.SET_COOKIE, clearRefresh.toString());
        response.addHeader(HttpHeaders.SET_COOKIE, clearCsrf.toString());
    }

    private String citesteCookie(HttpServletRequest request, String nume) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) return null;
        for (Cookie c : cookies) {
            if (nume.equals(c.getName())) return c.getValue();
        }
        return null;
    }

    @GetMapping("/captcha")
    @Operation(summary = "O întrebare aritmetică pentru formularul public (valabilă 5 minute, o singură folosire)")
    public CaptchaDto captcha() {
        return captchaService.genereaza();
    }

    @GetMapping("/judete")
    @Operation(summary = "Lista județelor")
    public List<JudetDto> judete() {
        return nomenclator.judete();
    }

    @GetMapping("/resurse")
    @Operation(summary = "Lista resurselor care pot fi cerute")
    public List<ResursaDto> resurse() {
        return nomenclator.resurse();
    }
}
