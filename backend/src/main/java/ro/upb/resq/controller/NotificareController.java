package ro.upb.resq.controller;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import ro.upb.resq.service.NotificareOutboxService;

import java.util.List;
import java.util.Map;

/** Gestionarea abonamentelor Web Push și a jurnalului Outbox de notificări (Etapa 5). */
@RestController
@RequestMapping("/api/notificari")
public class NotificareController {

    private final NotificareOutboxService notificari;

    public NotificareController(NotificareOutboxService notificari) {
        this.notificari = notificari;
    }

    @PostMapping("/push/abonament")
    @PreAuthorize("isAuthenticated()")
    public NotificareOutboxService.AbonamentPushDto aboneazaPush(@Valid @RequestBody AbonamentPushRequest req) {
        return notificari.inregistreazaPush(req.endpoint(), req.p256dh(), req.auth());
    }

    @DeleteMapping("/push/abonament")
    @PreAuthorize("isAuthenticated()")
    public void dezaboneazaPush(@RequestParam String endpoint) {
        notificari.stergePush(endpoint);
    }

    @GetMapping("/push/stare")
    @PreAuthorize("isAuthenticated()")
    public Map<String, Boolean> starePush() {
        return Map.of("abonat", notificari.areAbonamentPush());
    }

    @GetMapping("/mele")
    @PreAuthorize("isAuthenticated()")
    public List<NotificareOutboxService.NotificareDto> notificarileMele() {
        return notificari.notificarileMele();
    }

    @GetMapping("/outbox")
    @PreAuthorize("hasAnyRole('COORDONATOR', 'ADMIN')")
    public List<NotificareOutboxService.NotificareDto> outboxRecent() {
        return notificari.outboxRecent();
    }

    public record AbonamentPushRequest(
            @NotBlank @Size(max = 600) String endpoint,
            @NotBlank @Size(max = 255) String p256dh,
            @NotBlank @Size(max = 255) String auth
    ) {
    }
}
