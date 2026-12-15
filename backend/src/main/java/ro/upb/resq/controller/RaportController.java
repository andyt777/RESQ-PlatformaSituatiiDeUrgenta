package ro.upb.resq.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import ro.upb.resq.model.dto.RaportDto;
import ro.upb.resq.service.RaportService;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.Locale;

@RestController
@RequestMapping("/api/rapoarte")
@PreAuthorize("hasRole('COORDONATOR')")
@Tag(name = "Rapoarte", description = "Rapoarte operaționale pe județ și perioadă, inclusiv export CSV")
public class RaportController {

    private static final MediaType TEXT_CSV_UTF8 = new MediaType("text", "csv", StandardCharsets.UTF_8);

    private final RaportService raportService;

    public RaportController(RaportService raportService) {
        this.raportService = raportService;
    }

    @GetMapping
    @Operation(summary = "Raport operațional pe județ, incident și perioadă")
    public RaportDto raport(@RequestParam(required = false) String judet,
                            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate de,
                            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate pana,
                            @RequestParam(required = false) Long incidentId) {
        return incidentId == null
                ? raportService.genereaza(judet, de, pana)
                : raportService.genereaza(judet, de, pana, incidentId);
    }

    @GetMapping(value = "/csv", produces = "text/csv; charset=UTF-8")
    @Operation(summary = "Exportă raportul ca fișier CSV generat manual cu BufferedWriter")
    public ResponseEntity<byte[]> exportCsv(
            @RequestParam(required = false) String judet,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate de,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate pana,
            @RequestParam(required = false) Long incidentId) {
        String csv = incidentId == null
                ? raportService.exportaCsv(judet, de, pana)
                : raportService.exportaCsv(judet, de, pana, incidentId);
        String sufixJudet = (judet == null || judet.isBlank()) ? "toate" : judet.strip().toLowerCase(Locale.ROOT);
        String sufixIncident = incidentId == null ? "" : "-incident-" + incidentId;
        String numeFisier = "raport-resq-" + sufixJudet + sufixIncident + ".csv";

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(TEXT_CSV_UTF8);
        headers.setContentDisposition(ContentDisposition.attachment().filename(numeFisier).build());
        return ResponseEntity.ok().headers(headers).body(csv.getBytes(StandardCharsets.UTF_8));
    }
}
