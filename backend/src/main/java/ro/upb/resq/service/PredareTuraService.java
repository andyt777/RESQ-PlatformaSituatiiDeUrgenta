package ro.upb.resq.service;

import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ro.upb.resq.model.dto.PredareTuraDto;
import ro.upb.resq.model.entity.CerereAjutor;
import ro.upb.resq.model.entity.Incident;
import ro.upb.resq.model.entity.LotStoc;
import ro.upb.resq.model.entity.Misiune;
import ro.upb.resq.model.entity.Stoc;
import ro.upb.resq.model.enums.NivelUrgenta;
import ro.upb.resq.model.enums.StareIncident;
import ro.upb.resq.model.enums.StatusCerere;
import ro.upb.resq.repository.CerereAjutorRepository;
import ro.upb.resq.repository.CerereSpecificatii;
import ro.upb.resq.repository.IncidentRepository;
import ro.upb.resq.repository.LotStocRepository;
import ro.upb.resq.repository.MisiuneRepository;
import ro.upb.resq.repository.StocRepository;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Generează rezumatul predării de tură (ultimele 8 ore, configurabil) pe aria județelor coordonatorului:
 * cereri primite/rezolvate, cereri critice active, misiuni blocate, stocuri în scădere și loturi care
 * expiră curând (IMPLEMENTARE.md — Etapa 3).
 */
@Service
public class PredareTuraService {

    private final CerereAjutorRepository cereri;
    private final MisiuneRepository misiuni;
    private final StocRepository stocuri;
    private final LotStocRepository loturi;
    private final IncidentRepository incidente;
    private final LotStocService lotStocService;
    private final ScopingJudetService scoping;
    private final Clock clock;

    public PredareTuraService(CerereAjutorRepository cereri, MisiuneRepository misiuni,
                              StocRepository stocuri, LotStocRepository loturi,
                              IncidentRepository incidente, LotStocService lotStocService,
                              ScopingJudetService scoping, Clock clock) {
        this.cereri = cereri;
        this.misiuni = misiuni;
        this.stocuri = stocuri;
        this.loturi = loturi;
        this.incidente = incidente;
        this.lotStocService = lotStocService;
        this.scoping = scoping;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public PredareTuraDto genereaza(int ore) {
        int oreEf = Math.clamp(ore, 1, 72);
        LocalDateTime acum = LocalDateTime.now(clock);
        LocalDateTime prag = acum.minusHours(oreEf);
        Set<String> permise = scoping.judetePermise();

        if (permise != null && permise.isEmpty()) {
            return new PredareTuraDto(oreEf, acum, 0, 0, 0, 0, 0, List.of(), List.of(),
                    List.of("Nu ai niciun județ atribuit. Contactează administratorul."));
        }

        List<CerereAjutor> toateCererile = cereri.findAll(
                Specification.<CerereAjutor>unrestricted().and(CerereSpecificatii.dinJudete(permise)));

        long primite = toateCererile.stream()
                .filter(c -> !c.getDataCreare().isBefore(prag))
                .count();
        long rezolvate = toateCererile.stream()
                .filter(c -> c.getStatus() == StatusCerere.REZOLVATA
                        && c.getDataRezolvare() != null && !c.getDataRezolvare().isBefore(prag))
                .count();
        long criticeActive = toateCererile.stream()
                .filter(c -> c.getStatus().esteActiva() && c.getNivelUrgenta() == NivelUrgenta.CRITIC)
                .count();

        long misiuniBlocate = misiuni.findAll().stream()
                .filter(Misiune::isBlocata)
                .filter(m -> ScopingJudetService.permiteCod(permise, m.getCerere().getJudet().getCod()))
                .count();

        List<Incident> listaIncidente = permise == null
                ? incidente.findAllByOrderByInceputDesc()
                : incidente.findByJudetCodInOrderByInceputDesc(permise);
        long incidenteActive = listaIncidente.stream().filter(i -> i.getStare() == StareIncident.ACTIV).count();

        List<Stoc> stocuriPermise = stocuri.findToateCuDetalii().stream()
                .filter(s -> ScopingJudetService.permiteCod(permise, s.getAdapost().getJudet().getCod()))
                .toList();
        Map<Long, Double> orePeStoc = lotStocService.estimeazaOreRamase(stocuriPermise);

        List<PredareTuraDto.StocCriticPredareDto> inScadere = stocuriPermise.stream()
                .filter(s -> s.esteSubPrag()
                        || (orePeStoc.get(s.getId()) != null && orePeStoc.get(s.getId()) <= 48.0))
                .sorted(Comparator.comparing(s -> orePeStoc.getOrDefault(s.getId(), 9999.0)))
                .limit(8)
                .map(s -> new PredareTuraDto.StocCriticPredareDto(
                        s.getId(),
                        s.getAdapost().getId(),
                        s.getAdapost().getNume(),
                        s.getAdapost().getJudet().getCod(),
                        s.getResursa().getNume(),
                        s.getCantitate(),
                        s.getResursa().getUnitateMasura(),
                        orePeStoc.get(s.getId())))
                .toList();

        LocalDate azi = LocalDate.now(clock);
        List<String> loturiExpirare = loturi.findCareExpiraInCurand(azi, azi.plusDays(LotStocService.ZILE_PRAG_EXPIRARE))
                .stream()
                .filter(l -> ScopingJudetService.permiteCod(permise, l.getStoc().getAdapost().getJudet().getCod()))
                .limit(6)
                .map(l -> l.getStoc().getResursa().getNume() + " (" + l.getCodLot() + ", "
                        + l.getCantitate() + " " + l.getStoc().getResursa().getUnitateMasura()
                        + ") în " + l.getStoc().getAdapost().getNume() + " — expiră la " + l.getDataExpirare())
                .toList();

        List<String> puncte = new ArrayList<>();
        if (criticeActive > 0) {
            puncte.add(criticeActive + (criticeActive == 1 ? " cerere CRITICĂ activă" : " cereri CRITICE active")
                    + " necesită alocare imediată.");
        }
        if (misiuniBlocate > 0) {
            puncte.add(misiuniBlocate + (misiuniBlocate == 1 ? " misiune blocată" : " misiuni blocate")
                    + " după coduri greșite — verifică alertele.");
        }
        if (!inScadere.isEmpty()) {
            puncte.add(inScadere.size() + " stocuri sunt sub prag sau se apropie de epuizare.");
        }
        if (!loturiExpirare.isEmpty()) {
            puncte.add(loturiExpirare.size() + " loturi perisabile expiră în următoarele "
                    + LotStocService.ZILE_PRAG_EXPIRARE + " zile (consum FEFO prioritar).");
        }
        if (puncte.isEmpty()) {
            puncte.add("Tura este stabilă: fără blocaje sau stocuri critice pe aria ta.");
        }

        return new PredareTuraDto(
                oreEf, acum, primite, rezolvate, criticeActive, misiuniBlocate,
                incidenteActive, inScadere, loturiExpirare, puncte);
    }
}
