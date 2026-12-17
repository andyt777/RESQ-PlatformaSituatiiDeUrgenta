package ro.upb.resq.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import ro.upb.resq.model.dto.JudetDto;
import ro.upb.resq.model.dto.JurnalAuditDto;
import ro.upb.resq.model.dto.PaginaDto;
import ro.upb.resq.model.dto.UtilizatorDto;
import ro.upb.resq.model.dto.UtilizatorRequest;
import ro.upb.resq.model.enums.TipActiune;
import ro.upb.resq.service.AuditService;
import ro.upb.resq.service.JurnalAuditService;
import ro.upb.resq.service.NomenclatorService;
import ro.upb.resq.service.UtilizatorAdminService;

import java.time.LocalDate;
import java.util.List;

@RestController
@PreAuthorize("hasRole('ADMIN')")
@RequestMapping("/api/admin")
@Tag(name = "Administrare", description = "Conturi, județe și jurnalul de audit (ADMIN)")
public class AdminController {

    private final UtilizatorAdminService utilizatori;
    private final NomenclatorService nomenclator;
    private final JurnalAuditService jurnal;
    private final AuditService auditService;

    public AdminController(UtilizatorAdminService utilizatori, NomenclatorService nomenclator,
                           JurnalAuditService jurnal, AuditService auditService) {
        this.utilizatori = utilizatori;
        this.nomenclator = nomenclator;
        this.jurnal = jurnal;
        this.auditService = auditService;
    }

    @GetMapping("/utilizatori")
    @Operation(summary = "Toate conturile (fără parole)")
    public List<UtilizatorDto> utilizatori() {
        return utilizatori.lista();
    }

    @PostMapping("/utilizatori")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Creează un cont (pentru VOLUNTAR: și telefon, județ, abilități)")
    public UtilizatorDto creeazaUtilizator(@Valid @RequestBody UtilizatorRequest cerere) {
        return utilizatori.creeaza(cerere);
    }

    @PutMapping("/utilizatori/{id}")
    @Operation(summary = "Editează un cont (parola lipsă = neschimbată)")
    public UtilizatorDto editeazaUtilizator(@PathVariable Long id, @Valid @RequestBody UtilizatorRequest cerere) {
        return utilizatori.editeaza(id, cerere);
    }

    @GetMapping("/judete")
    @Operation(summary = "Toate județele")
    public List<JudetDto> judete() {
        return nomenclator.judete();
    }

    @PostMapping("/judete")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Adaugă un județ")
    public JudetDto creeazaJudet(@Valid @RequestBody JudetDto cerere) {
        return nomenclator.creeazaJudet(cerere);
    }

    @PutMapping("/judete/{id}")
    @Operation(summary = "Editează un județ")
    public JudetDto editeazaJudet(@PathVariable Long id, @Valid @RequestBody JudetDto cerere) {
        return nomenclator.editeazaJudet(id, cerere);
    }

    @GetMapping("/audit")
    @Operation(summary = "Jurnalul de audit, filtrat și paginat (cele mai noi primele)")
    public PaginaDto<JurnalAuditDto> audit(
            @RequestParam(required = false) Long utilizator,
            @RequestParam(required = false) TipActiune actiune,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate de,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate pana,
            @RequestParam(defaultValue = "0") int pagina,
            @RequestParam(defaultValue = "20") int dimensiune) {
        return jurnal.cauta(utilizator, actiune, de, pana, pagina, dimensiune);
    }

    @GetMapping("/audit/verificare")
    @Operation(summary = "Verifică integritatea lanțului de hash-uri SHA-256 din jurnalul de audit (Etapa 7)")
    public AuditService.RaportIntegritateAuditDto verificaIntegritateAudit() {
        return auditService.verificaIntegritateLant();
    }
}
