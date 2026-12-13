package ro.upb.resq.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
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

    public AuthController(AuthService authService, CaptchaService captchaService, NomenclatorService nomenclator) {
        this.authService = authService;
        this.captchaService = captchaService;
        this.nomenclator = nomenclator;
    }

    @PostMapping("/auth/login")
    @Operation(summary = "Autentificare: întoarce un JWT de pus în antetul Authorization: Bearer <token>")
    public LoginDto login(@Valid @RequestBody LoginRequest cerere) {
        return authService.login(cerere.getEmail(), cerere.getParola());
    }

    @PostMapping("/auth/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Deconectare: invalidează toate tokenurile emise pentru contul curent")
    public void logout() {
        authService.logout();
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
