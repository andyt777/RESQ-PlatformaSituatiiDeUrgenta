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
import ro.upb.resq.model.enums.CategorieAnunt;
import ro.upb.resq.service.AvertizareMeteoService;
import ro.upb.resq.service.ComunicareDonatiiRefacereService;
import ro.upb.resq.service.Partener3WService;

import java.util.List;

@RestController
@RequestMapping("/api")
@Tag(name = "Comunicare, Donații, 3W & Meteo (Etapa 6)", description = "Anunțuri oficiale, nevoi verificate, donații, 3W ONG, revendicări, refacere și meteo")
public class ComunicareParteneriController {

    private final ComunicareDonatiiRefacereService comunicareService;
    private final Partener3WService partenerService;
    private final AvertizareMeteoService meteoService;

    public ComunicareParteneriController(ComunicareDonatiiRefacereService comunicareService,
                                         Partener3WService partenerService,
                                         AvertizareMeteoService meteoService) {
        this.comunicareService = comunicareService;
        this.partenerService = partenerService;
        this.meteoService = meteoService;
    }

    // ---- Anunțuri oficiale & „De ce avem nevoie” ----

    @GetMapping("/anunturi")
    @Operation(summary = "Listează anunțurile oficiale publice (adăpostire pe loc, refugiați, meteo)")
    public List<ComunicareDonatiiRefacereService.AnuntDto> listeazaAnunturi(
            @RequestParam(required = false) String judet,
            @RequestParam(required = false) String limba,
            @RequestParam(required = false) CategorieAnunt categorie) {
        return comunicareService.listeazaAnunturi(judet, limba, categorie);
    }

    @PostMapping("/anunturi")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN', 'COORDONATOR')")
    @Operation(summary = "Publică un anunț oficial (auditat)")
    public ComunicareDonatiiRefacereService.AnuntDto publicaAnunt(
            @RequestBody ComunicareDonatiiRefacereService.AnuntRequest req) {
        return comunicareService.publicaAnunt(req);
    }

    @GetMapping("/nevoi-publice")
    @Operation(summary = "Lista publică „De ce avem nevoie” (nevoi verificate + eticheta STOP donații)")
    public List<ComunicareDonatiiRefacereService.NevoieVerificataDto> nevoiPublice(
            @RequestParam(required = false) String judet) {
        return comunicareService.calculeazaNevoiVerificate(judet);
    }

    // ---- Oferte & Promisiuni de donație pe interval orar ----

    @GetMapping("/donatii/oferte")
    @PreAuthorize("hasAnyRole('ADMIN', 'COORDONATOR', 'PARTENER')")
    @Operation(summary = "Listează ofertele de donație (separate de nevoile verificate)")
    public List<ComunicareDonatiiRefacereService.OfertaDto> listeazaOferte() {
        return comunicareService.listeazaOferte();
    }

    @PostMapping("/donatii/oferte")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Înregistrează o ofertă publică de donație")
    public ComunicareDonatiiRefacereService.OfertaDto creeazaOferta(
            @RequestBody ComunicareDonatiiRefacereService.OfertaRequest req) {
        return comunicareService.creeazaOferta(req);
    }

    @GetMapping("/donatii/promisiuni")
    @PreAuthorize("hasAnyRole('ADMIN', 'COORDONATOR', 'PARTENER')")
    @Operation(summary = "Listează promisiunile de donație programate pe intervale orare")
    public List<ComunicareDonatiiRefacereService.PromisiuneDto> listeazaPromisiuni() {
        return comunicareService.listeazaPromisiuni();
    }

    @PostMapping("/donatii/promisiuni")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Programează o promisiune de donație pe interval orar (respectă STOP donații)")
    public ComunicareDonatiiRefacereService.PromisiuneDto programeazaPromisiune(
            @RequestBody ComunicareDonatiiRefacereService.PromisiuneRequest req) {
        return comunicareService.programeazaPromisiune(req);
    }

    // ---- Faza de refacere post-incident ----

    @GetMapping("/refacere/pagube")
    @PreAuthorize("hasAnyRole('ADMIN', 'COORDONATOR', 'INGINER', 'PARTENER')")
    @Operation(summary = "Listează evaluările de pagube și nevoile pe termen lung (refacere)")
    public List<ComunicareDonatiiRefacereService.PagubaDto> listeazaPagube(
            @RequestParam(required = false) Long incidentId) {
        return comunicareService.listeazaPagube(incidentId);
    }

    @PostMapping("/refacere/pagube")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN', 'COORDONATOR', 'INGINER')")
    @Operation(summary = "Înregistrează o pagubă și nevoia pe termen lung în faza de refacere")
    public ComunicareDonatiiRefacereService.PagubaDto adaugaPaguba(
            @RequestBody ComunicareDonatiiRefacereService.PagubaRequest req) {
        return comunicareService.adaugaPaguba(req);
    }

    // ---- 3W Parteneri & Revendicare cereri cu confidențialitate progresivă ----

    @GetMapping("/localitati")
    @PreAuthorize("hasAnyRole('PARTENER', 'COORDONATOR', 'ADMIN')")
    @Operation(summary = "Listează localitățile (pentru acoperirea 3W)")
    public List<Partener3WService.LocalitateScurtDto> listeazaLocalitati(
            @RequestParam(required = false) String judet) {
        return partenerService.listeazaLocalitati(judet);
    }

    @GetMapping("/parteneri/3w")
    @PreAuthorize("hasAnyRole('PARTENER', 'COORDONATOR', 'ADMIN')")
    @Operation(summary = "Listează acoperirea 3W (Cine face Ce și Unde)")
    public List<Partener3WService.AcoperireDto> listeazaAcoperiri(@RequestParam(required = false) String judet) {
        return partenerService.listeazaAcoperiri(judet);
    }

    @PostMapping("/parteneri/3w")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('PARTENER', 'COORDONATOR', 'ADMIN')")
    @Operation(summary = "Adaugă o înregistrare 3W de acoperire pe localitate, resursă și perioadă")
    public Partener3WService.AcoperireDto adaugaAcoperire(@RequestBody Partener3WService.AcoperireRequest req) {
        return partenerService.adaugaAcoperire(req);
    }

    @GetMapping("/parteneri/3w/avertizari")
    @PreAuthorize("hasAnyRole('PARTENER', 'COORDONATOR', 'ADMIN')")
    @Operation(summary = "Detectează suprapuneri 3W și localități neacoperite")
    public List<Partener3WService.Avertizare3WDto> avertizari3W(@RequestParam(required = false) String judet) {
        return partenerService.analizeazaSuprapuneriSiLacune(judet);
    }

    @GetMapping("/parteneri/cereri")
    @PreAuthorize("hasAnyRole('PARTENER', 'COORDONATOR', 'ADMIN')")
    @Operation(summary = "Cereri active pentru parteneri (zonă aproximativă înainte de revendicare)")
    public List<Partener3WService.CererePartenerDto> cereriPartener(@RequestParam(required = false) String judet) {
        return partenerService.listeazaCereriPentruPartener(judet);
    }

    @PostMapping("/parteneri/cereri/{cerereId}/revendica")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('PARTENER', 'COORDONATOR', 'ADMIN')")
    @Operation(summary = "Revendică o cerere și deblochează adresa exactă (auditat, expiră după 2h)")
    public Partener3WService.RevendicareDto revendicaCerere(@PathVariable Long cerereId) {
        return partenerService.revendicaCerere(cerereId);
    }

    @GetMapping("/parteneri/revendicari")
    @PreAuthorize("hasAnyRole('PARTENER', 'COORDONATOR', 'ADMIN')")
    @Operation(summary = "Listează revendicările de cereri (coordonatorul vede tot)")
    public List<Partener3WService.RevendicareDto> listeazaRevendicari() {
        return partenerService.listeazaRevendicari();
    }

    public record AnulareRevendicareRequest(String motiv) {}

    @PutMapping("/parteneri/revendicari/{id}/anuleaza")
    @PreAuthorize("hasAnyRole('PARTENER', 'COORDONATOR', 'ADMIN')")
    @Operation(summary = "Anulează o revendicare (coordonatorul poate anula orice revendicare)")
    public Partener3WService.RevendicareDto anuleazaRevendicare(
            @PathVariable Long id, @RequestBody(required = false) AnulareRevendicareRequest req) {
        return partenerService.anuleazaRevendicare(id, req == null ? null : req.motiv());
    }

    // ---- Avertizări meteo publice ----

    @GetMapping("/meteo/avertizari")
    @Operation(summary = "Listează avertizările meteo active și recomandările de pregătire stocuri")
    public List<AvertizareMeteoService.AvertizareMeteoDto> avertizariMeteo(
            @RequestParam(required = false) String judet) {
        return meteoService.listeazaActive(judet);
    }

    @PostMapping("/meteo/sincronizeaza")
    @PreAuthorize("hasAnyRole('ADMIN', 'COORDONATOR')")
    @Operation(summary = "Reîmprospătează avertizările meteo din Open-Meteo (sau fallback local)")
    public List<AvertizareMeteoService.AvertizareMeteoDto> sincronizeazaMeteo() {
        return meteoService.sincronizeaza();
    }
}
