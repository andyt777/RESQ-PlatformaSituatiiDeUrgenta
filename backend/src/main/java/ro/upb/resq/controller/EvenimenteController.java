package ro.upb.resq.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import ro.upb.resq.service.EvenimenteSseService;
import ro.upb.resq.service.ScopingJudetService;

/** Stream Server-Sent Events pentru actualizări în timp real pe coadă, hartă și alerte (Etapa 3). */
@RestController
@RequestMapping("/api/evenimente")
@PreAuthorize("hasAnyRole('COORDONATOR', 'ADMIN')")
@Tag(name = "Evenimente live (SSE)", description = "Actualizări în timp real pe virtual threads")
public class EvenimenteController {

    private final EvenimenteSseService sse;
    private final ScopingJudetService scoping;

    public EvenimenteController(EvenimenteSseService sse, ScopingJudetService scoping) {
        this.sse = sse;
        this.scoping = scoping;
    }

    @GetMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    @Operation(summary = "Deschide fluxul SSE cu evenimente filtrate pe județele utilizatorului")
    public SseEmitter stream() {
        return sse.aboneaza(scoping.judetePermise());
    }
}
