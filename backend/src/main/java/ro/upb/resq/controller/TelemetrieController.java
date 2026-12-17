package ro.upb.resq.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import ro.upb.resq.security.CorelareFiltru;

/** Primește rapoarte de erori necaptate din frontend (fără date personale), corelate prin X-Correlation-Id. */
@RestController
@RequestMapping("/api/telemetrie")
@Tag(name = "Observabilitate", description = "Raportare erori client corelate cu X-Correlation-Id")
public class TelemetrieController {

    private static final Logger log = LoggerFactory.getLogger(TelemetrieController.class);

    public record EroareClientRequest(String mesaj, String ruta, String componenta, String versiuneApp) {}

    @PostMapping("/erori-client")
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Operation(summary = "Înregistrează o eroare neașteptată din frontend în logurile structurate")
    public void raporteazaEroareClient(@RequestBody(required = false) EroareClientRequest req) {
        if (req == null) return;
        String mesaj = trunchiaza(req.mesaj(), 300);
        String ruta = trunchiaza(req.ruta(), 120);
        String comp = trunchiaza(req.componenta(), 80);
        log.warn("Eroare frontend [cid={}] ruta={} componenta={} mesaj={}",
                MDC.get(CorelareFiltru.CHEIE_MDC), ruta, comp, mesaj);
    }

    private String trunchiaza(String s, int max) {
        if (s == null) return "";
        String curat = s.replaceAll("[\\r\\n]+", " ").trim();
        return curat.length() <= max ? curat : curat.substring(0, max);
    }
}
