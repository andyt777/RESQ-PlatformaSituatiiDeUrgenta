package ro.upb.resq.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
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
import ro.upb.resq.model.dto.CerereCreataDto;
import ro.upb.resq.model.enums.StareFacilitate;
import ro.upb.resq.service.FacilitateCriticaService;
import ro.upb.resq.service.ProtectieSiCutremurService;

import java.util.List;

@RestController
@RequestMapping("/api")
@Tag(name = "Facilități critice & Protecție (Etapa 6)", description = "Facilități critice, spitale, cutremur, vulnerabili, evacuare")
public class FacilitatiSiProtectieController {

    private final FacilitateCriticaService facilitatiService;
    private final ProtectieSiCutremurService protectieService;

    public FacilitatiSiProtectieController(FacilitateCriticaService facilitatiService,
                                           ProtectieSiCutremurService protectieService) {
        this.facilitatiService = facilitatiService;
        this.protectieService = protectieService;
    }

    // ---- Facilități critice & Spitale ----

    @GetMapping("/facilitati")
    @Operation(summary = "Listează facilitățile critice (public, pentru hartă)")
    public List<FacilitateCriticaService.FacilitateDto> listeazaFacilitati(
            @RequestParam(required = false) String judet,
            @RequestParam(required = false) String tip) {
        return facilitatiService.listeaza(judet, tip);
    }

    @PostMapping("/facilitati")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN', 'COORDONATOR')")
    @Operation(summary = "Adaugă o facilitate critică (SPITAL, PUNCT_DISTRIBUTIE, CENTRU_TERMIC, PUNCT_INCARCARE)")
    public FacilitateCriticaService.FacilitateDto creeazaFacilitate(
            @RequestBody FacilitateCriticaService.CreareFacilitateRequest req) {
        return facilitatiService.creeaza(req);
    }

    public record StareFacilitateRequest(StareFacilitate stare, Integer ocupare) {}

    @PutMapping("/facilitati/{id}/stare")
    @PreAuthorize("hasAnyRole('ADMIN', 'COORDONATOR', 'SPITAL')")
    @Operation(summary = "Actualizează starea și ocuparea unei facilități critice")
    public FacilitateCriticaService.FacilitateDto actualizeazaStare(
            @PathVariable Long id, @RequestBody StareFacilitateRequest req) {
        return facilitatiService.actualizeazaStare(id, req == null ? null : req.stare(),
                req == null ? null : req.ocupare());
    }

    @GetMapping("/spitale/mele")
    @PreAuthorize("hasAnyRole('SPITAL', 'ADMIN', 'COORDONATOR')")
    @Operation(summary = "Listează spitalele asociate contului curent")
    public List<FacilitateCriticaService.FacilitateDto> spitaleleMele() {
        return facilitatiService.spitaleleMele();
    }

    @PutMapping("/spitale/{id}/capacitate")
    @PreAuthorize("hasAnyRole('SPITAL', 'ADMIN', 'COORDONATOR')")
    @Operation(summary = "Actualizează capacitatea declarată a spitalului (paturi, ATI, stare)")
    public FacilitateCriticaService.FacilitateDto actualizeazaSpital(
            @PathVariable Long id, @RequestBody FacilitateCriticaService.ActualizareSpitalRequest req) {
        return facilitatiService.actualizeazaSpital(id, req);
    }

    @PostMapping("/spitale/cereri-institutionale")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('SPITAL', 'ADMIN', 'COORDONATOR')")
    @Operation(summary = "Trimite o cerere instituțională de resurse cu prioritate separată (fără date despre pacienți)")
    public CerereCreataDto cerereInstitutionala(
            @RequestBody FacilitateCriticaService.CerereInstitutionalaRequest req) {
        return facilitatiService.creeazaCerereInstitutionala(req);
    }

    // ---- Cutremur: „Sunt în siguranță”, persoane dispărute, evaluări clădiri ----

    @GetMapping("/siguranta")
    @Operation(summary = "Caută marcaje publice „Sunt în siguranță”")
    public List<ProtectieSiCutremurService.MarcajDto> listeazaMarcaje(@RequestParam(required = false) String q) {
        return protectieService.listeazaMarcaje(q);
    }

    @PostMapping("/siguranta")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Publică un marcaj minimal „Sunt în siguranță”")
    public ProtectieSiCutremurService.MarcajDto adaugaMarcaj(
            @RequestBody ProtectieSiCutremurService.MarcajRequest req) {
        return protectieService.adaugaMarcaj(req);
    }

    @GetMapping("/disparuti")
    @PreAuthorize("hasAnyRole('ADMIN', 'COORDONATOR', 'PARTENER')")
    @Operation(summary = "Listează persoanele dispărute (acces controlat)")
    public List<ProtectieSiCutremurService.DisparutDto> listeazaDisparuti() {
        return protectieService.listeazaDisparuti();
    }

    @PostMapping("/disparuti")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN', 'COORDONATOR', 'PARTENER')")
    @Operation(summary = "Raportează o persoană dispărută (acces controlat)")
    public ProtectieSiCutremurService.DisparutDto raporteazaDisparut(
            @RequestBody ProtectieSiCutremurService.DisparutRequest req) {
        return protectieService.raporteazaDisparut(req);
    }

    @PutMapping("/disparuti/{id}/gasit")
    @PreAuthorize("hasAnyRole('ADMIN', 'COORDONATOR', 'PARTENER')")
    @Operation(summary = "Marchează o persoană dispărută ca fiind găsită")
    public ProtectieSiCutremurService.DisparutDto marcheazaGasit(@PathVariable Long id) {
        return protectieService.marcheazaGasit(id);
    }

    @GetMapping("/cladiri/evaluari")
    @PreAuthorize("hasAnyRole('INGINER', 'ADMIN', 'COORDONATOR', 'PARTENER')")
    @Operation(summary = "Listează evaluările structurale ale clădirilor și adăposturilor")
    public List<ProtectieSiCutremurService.EvaluareCladireDto> listeazaEvaluariCladiri() {
        return protectieService.listeazaEvaluariCladiri();
    }

    @PostMapping("/cladiri/evaluari")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('INGINER', 'ADMIN', 'COORDONATOR')")
    @Operation(summary = "Înregistrează o evaluare structurală (rol INGINER; actualizează starea adăpostului)")
    public ProtectieSiCutremurService.EvaluareCladireDto evalueazaCladire(
            @RequestBody ProtectieSiCutremurService.EvaluareCladireRequest req) {
        return protectieService.evalueazaCladire(req);
    }

    // ---- Registrul persoanelor vulnerabile ----

    @GetMapping("/vulnerabili")
    @PreAuthorize("hasAnyRole('ADMIN', 'COORDONATOR')")
    @Operation(summary = "Listează persoanele vulnerabile înscrise cu consimțământ GDPR")
    public List<ProtectieSiCutremurService.VulnerabilDto> listeazaVulnerabili(
            @RequestParam(required = false) String judet) {
        return protectieService.listeazaVulnerabili(judet);
    }

    @PostMapping("/vulnerabili")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Înscriere voluntară (cu consimțământ GDPR) în registrul persoanelor vulnerabile")
    public ProtectieSiCutremurService.VulnerabilDto inscrieVulnerabil(
            @RequestBody ProtectieSiCutremurService.VulnerabilRequest req) {
        return protectieService.inscrieVulnerabil(req);
    }

    @PutMapping("/vulnerabili/{id}/contactat")
    @PreAuthorize("hasAnyRole('ADMIN', 'COORDONATOR')")
    @Operation(summary = "Marchează o persoană vulnerabilă ca fiind contactată la incident (auditat)")
    public ProtectieSiCutremurService.VulnerabilDto marcheazaContactat(@PathVariable Long id) {
        return protectieService.marcheazaContactat(id);
    }

    // ---- Transport la evacuare ----

    @GetMapping("/evacuare/vehicule")
    @PreAuthorize("hasAnyRole('ADMIN', 'COORDONATOR', 'PARTENER')")
    @Operation(summary = "Listează vehiculele de evacuare și locurile libere")
    public List<ProtectieSiCutremurService.VehiculDto> listeazaVehicule() {
        return protectieService.listeazaVehicule();
    }

    @PostMapping("/evacuare/vehicule")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN', 'COORDONATOR', 'PARTENER')")
    @Operation(summary = "Adaugă un vehicul pentru evacuare")
    public ProtectieSiCutremurService.VehiculDto adaugaVehicul(
            @RequestBody ProtectieSiCutremurService.VehiculRequest req) {
        return protectieService.adaugaVehicul(req);
    }

    public record OcupareVehiculRequest(int locuriOcupate, Boolean disponibil) {}

    @PutMapping("/evacuare/vehicule/{id}/ocupare")
    @PreAuthorize("hasAnyRole('ADMIN', 'COORDONATOR', 'PARTENER')")
    @Operation(summary = "Actualizează locurile ocupate și disponibilitatea unui vehicul")
    public ProtectieSiCutremurService.VehiculDto actualizeazaOcupare(
            @PathVariable Long id, @RequestBody OcupareVehiculRequest req) {
        return protectieService.actualizeazaOcupareVehicul(id, req == null ? 0 : req.locuriOcupate(),
                req == null ? null : req.disponibil());
    }

    @GetMapping("/evacuare/potriviri")
    @PreAuthorize("hasAnyRole('ADMIN', 'COORDONATOR', 'PARTENER')")
    @Operation(summary = "Potrivește cererile active de EVACUARE cu vehiculele disponibile")
    public List<ProtectieSiCutremurService.PotrivireEvacuareDto> potrivesteEvacuari(
            @RequestParam(required = false) String judet) {
        return protectieService.potrivesteEvacuari(judet);
    }
}
