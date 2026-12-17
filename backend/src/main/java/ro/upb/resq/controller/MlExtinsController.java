package ro.upb.resq.controller;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import ro.upb.resq.model.enums.TipSugestieFeedback;
import ro.upb.resq.service.MlExtinsService;

import java.util.List;

/**
 * Extensii ML clasic (Etapa 4): feedback 👍/👎 pe sugestii, prognoza cererilor pe zone
 * și sugestii de mutare a stocurilor între adăposturi (cu confirmare umană).
 */
@RestController
@RequestMapping("/api/ml")
@PreAuthorize("hasAnyRole('COORDONATOR', 'ADMIN')")
public class MlExtinsController {

    private final MlExtinsService mlExtins;

    public MlExtinsController(MlExtinsService mlExtins) {
        this.mlExtins = mlExtins;
    }

    @PostMapping("/feedback")
    public MlExtinsService.FeedbackDto inregistreazaFeedback(@Valid @RequestBody FeedbackRequest req) {
        return mlExtins.inregistreazaFeedback(req.tipSugestie(), req.entitateId(), req.util(), req.comentariu());
    }

    @GetMapping("/feedback/sumar")
    public List<MlExtinsService.SumarFeedbackDto> sumarFeedback() {
        return mlExtins.sumarFeedback();
    }

    @GetMapping("/prognoza-zone")
    public List<MlExtinsService.PrognozaZonaDto> prognozaZone(@RequestParam(required = false) String judet) {
        return mlExtins.prognozaCereriPeZone(judet);
    }

    @GetMapping("/sugestii-transfer-stoc")
    public List<MlExtinsService.SugestieTransferStocDto> sugestiiTransfer(@RequestParam(required = false) String judet) {
        return mlExtins.sugestiiTransferStoc(judet);
    }

    @PostMapping("/transfer-stoc")
    public void executaTransfer(@Valid @RequestBody TransferStocRequest req) {
        mlExtins.executaTransferStoc(req.stocSursaId(), req.stocDestinatieId(), req.cantitate());
    }

    public record FeedbackRequest(
            @NotNull TipSugestieFeedback tipSugestie,
            Long entitateId,
            boolean util,
            @Size(max = 500) String comentariu
    ) {
    }

    public record TransferStocRequest(
            @NotNull Long stocSursaId,
            @NotNull Long stocDestinatieId,
            @Min(1) int cantitate
    ) {
    }
}
