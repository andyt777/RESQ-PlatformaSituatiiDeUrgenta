package ro.upb.resq.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import ro.upb.resq.service.ReplayService;

@RestController
@RequestMapping("/api/replay")
@PreAuthorize("hasAnyRole('ADMIN', 'COORDONATOR', 'PARTENER')")
@Tag(name = "Replay al crizei (Etapa 8)", description = "Cronologie time-lapse pe hartă din cereri, misiuni și jurnalul de audit")
public class ReplayController {

    private final ReplayService replayService;

    public ReplayController(ReplayService replayService) {
        this.replayService = replayService;
    }

    @GetMapping
    @Operation(summary = "Returnează cronologia ordonată de evenimente pentru Replay time-lapse")
    public ReplayService.ReplayRezultatDto obtineReplay(
            @RequestParam(required = false) Long incidentId,
            @RequestParam(required = false) String judet) {
        return replayService.construiesteReplay(incidentId, judet);
    }
}
