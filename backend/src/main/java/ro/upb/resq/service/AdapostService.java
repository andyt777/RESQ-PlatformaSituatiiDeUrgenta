package ro.upb.resq.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ro.upb.resq.audit.Auditat;
import ro.upb.resq.exception.AdapostPlinException;
import ro.upb.resq.exception.ResursaInexistentaException;
import ro.upb.resq.model.dto.AdapostDto;
import ro.upb.resq.model.dto.AdapostRequest;
import ro.upb.resq.model.dto.StocDto;
import ro.upb.resq.model.entity.Adapost;
import ro.upb.resq.model.entity.Judet;
import ro.upb.resq.model.entity.Resursa;
import ro.upb.resq.model.entity.Stoc;
import ro.upb.resq.repository.AdapostRepository;
import ro.upb.resq.repository.JudetRepository;
import ro.upb.resq.repository.ResursaRepository;
import ro.upb.resq.model.enums.TipActiune;
import ro.upb.resq.repository.StocRepository;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static ro.upb.resq.service.AuditService.detalii;

@Service
public class AdapostService {

    private final AdapostRepository adaposturi;
    private final JudetRepository judete;
    private final StocRepository stocuri;
    private final ResursaRepository resurse;
    private final AuditService audit;
    private final PrognozaStocService prognozaStoc;
    private final ScopingJudetService scoping;
    private final LotStocService loturi;

    @Autowired
    public AdapostService(AdapostRepository adaposturi, JudetRepository judete,
                          StocRepository stocuri, ResursaRepository resurse, AuditService audit,
                          PrognozaStocService prognozaStoc, ScopingJudetService scoping,
                          LotStocService loturi) {
        this.adaposturi = adaposturi;
        this.judete = judete;
        this.stocuri = stocuri;
        this.resurse = resurse;
        this.audit = audit;
        this.prognozaStoc = prognozaStoc;
        this.scoping = scoping;
        this.loturi = loturi;
    }

    AdapostService(AdapostRepository adaposturi, JudetRepository judete,
                   StocRepository stocuri, ResursaRepository resurse, AuditService audit,
                   PrognozaStocService prognozaStoc) {
        this(adaposturi, judete, stocuri, resurse, audit, prognozaStoc, null, null);
    }

    /** Toate adăposturile sau, dacă se dă un cod, doar cele din județul respectiv. */
    @Transactional(readOnly = true)
    public List<AdapostDto> listeaza(String judetCod) {
        if (scoping != null) {
            Set<String> permise = scoping.rezolvaFiltruJudet(judetCod);
            if (permise != null && permise.isEmpty()) {
                return List.of();
            }
            List<Adapost> rezultat = (judetCod == null || judetCod.isBlank())
                    ? adaposturi.findToateCuJudet()
                    : adaposturi.findDinJudet(judetCod.trim().toUpperCase());
            return rezultat.stream()
                    .filter(a -> ScopingJudetService.permiteCod(permise, a.getJudet().getCod()))
                    .map(AdapostDto::din)
                    .toList();
        }
        List<Adapost> rezultat = (judetCod == null || judetCod.isBlank())
                ? adaposturi.findToateCuJudet()
                : adaposturi.findDinJudet(judetCod.trim().toUpperCase());
        return rezultat.stream().map(AdapostDto::din).toList();
    }

    @Transactional(readOnly = true)
    public AdapostDto obtine(Long id) {
        return AdapostDto.din(gaseste(id));
    }

    @Transactional
    @Auditat(actiune = TipActiune.CREARE_ADAPOST, entitate = "Adapost")
    public AdapostDto creeaza(AdapostRequest cerere) {
        verificaCapacitatea(cerere.getOcupare(), cerere.getCapacitate());
        Judet judet = judet(cerere.getJudetCod());
        if (scoping != null) {
            scoping.verificaAccesJudet(judet.getCod());
        }
        Adapost adapost = new Adapost(cerere.getNume().trim(), cerere.getAdresa().trim(),
                cerere.getLatitudine(), cerere.getLongitudine(),
                cerere.getCapacitate(), cerere.getOcupare(), judet);
        adapost.setAcceptaAnimale(cerere.isAcceptaAnimale());
        adapost.setCodQrCheckin(genereazaCodQr(judet.getCod()));
        Adapost salvat = adaposturi.save(adapost);
        initializeazaStocuri(salvat);
        return AdapostDto.din(salvat);
    }

    private String genereazaCodQr(String judetCod) {
        String rand = java.util.UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase();
        return "QR-" + judetCod.toUpperCase() + "-" + rand;
    }

    /** Check-in / check-out cu QR la intrarea în adăpost: actualizează ocuparea automat (Etapa 6). */
    @Transactional
    public AdapostDto checkinQr(Long id, String codQr, int persoane) {
        if (persoane == 0 || persoane < -20 || persoane > 50) {
            throw new jakarta.validation.ValidationException("Numărul de persoane trebuie să fie între -20 și 50 (diferit de 0).");
        }
        Adapost adapost = gaseste(id);
        if (adapost.getCodQrCheckin() == null || adapost.getCodQrCheckin().isBlank()) {
            adapost.setCodQrCheckin(genereazaCodQr(adapost.getJudet().getCod()));
        }
        if (codQr == null || !adapost.getCodQrCheckin().equalsIgnoreCase(codQr.trim())) {
            throw new jakarta.validation.ValidationException("Cod QR invalid pentru acest adăpost.");
        }
        if (persoane > 0 && adapost.getStareCladire() != ro.upb.resq.model.enums.StareCladire.SIGURA) {
            throw new jakarta.validation.ValidationException(
                    "Adăpostul nu poate primi persoane noi: evaluarea structurală este " + adapost.getStareCladire() + ".");
        }
        int nouaOcupare = Math.max(0, adapost.getOcupare() + persoane);
        verificaCapacitatea(nouaOcupare, adapost.getCapacitate());
        adapost.setOcupare(nouaOcupare);
        audit.inregistreaza(TipActiune.CHECKIN_QR_ADAPOST, "Adapost", id,
                detalii("deltaPersoane", persoane, "ocupareNoua", nouaOcupare, "capacitate", adapost.getCapacitate()));
        return AdapostDto.din(adapost);
    }

    /** Asigură un cod QR generat pentru un adăpost existent (ex. adăposturi din seed). */
    @Transactional
    public AdapostDto obtineSauGenereazaQr(Long id) {
        Adapost adapost = gaseste(id);
        if (adapost.getCodQrCheckin() == null || adapost.getCodQrCheckin().isBlank()) {
            adapost.setCodQrCheckin(genereazaCodQr(adapost.getJudet().getCod()));
        }
        return AdapostDto.din(adapost);
    }

    /**
     * Un adăpost nou primește câte un stoc gol pentru fiecare resursă cunoscută,
     * ca donațiile să poată fi înregistrate imediat prin POST /stocuri/{id}/miscari.
     */
    private void initializeazaStocuri(Adapost adapost) {
        for (Resursa resursa : resurse.findAll()) {
            stocuri.save(new Stoc(adapost, resursa, 0));
        }
    }

    @Transactional
    public AdapostDto editeaza(Long id, AdapostRequest cerere) {
        verificaCapacitatea(cerere.getOcupare(), cerere.getCapacitate());
        Adapost adapost = gaseste(id);
        Judet judetNou = judet(cerere.getJudetCod());
        if (scoping != null) {
            scoping.verificaAccesJudet(judetNou.getCod());
        }
        var inainte = detalii("nume", adapost.getNume(), "capacitate", adapost.getCapacitate(),
                "ocupare", adapost.getOcupare(), "judet", adapost.getJudet().getCod());
        adapost.setNume(cerere.getNume().trim());
        adapost.setAdresa(cerere.getAdresa().trim());
        adapost.setLatitudine(cerere.getLatitudine());
        adapost.setLongitudine(cerere.getLongitudine());
        adapost.setCapacitate(cerere.getCapacitate());
        adapost.setOcupare(cerere.getOcupare());
        adapost.setAcceptaAnimale(cerere.isAcceptaAnimale());
        adapost.setJudet(judetNou);
        audit.inregistreaza(TipActiune.EDITARE_ADAPOST, "Adapost", id, detalii("inainte", inainte, "dupa", detalii(
                "nume", adapost.getNume(), "capacitate", adapost.getCapacitate(),
                "ocupare", adapost.getOcupare(), "judet", adapost.getJudet().getCod())));
        return AdapostDto.din(adapost);
    }

    /**
     * Stocurile adăpostului, îmbogățite cu prognoza în zile din serviciul ML (null dacă ML lipsește).
     * Intenționat FĂRĂ @Transactional: apelul HTTP către ML nu trebuie să țină o tranzacție deschisă.
     * Fiecare citire are tranzacția ei scurtă, iar findByAdapostId încarcă deja resursa și adăpostul.
     */
    public List<StocDto> stocuri(Long adapostId) {
        gaseste(adapostId);
        List<Stoc> lista = stocuri.findByAdapostId(adapostId);
        Map<Long, Double> zilePeStoc = prognozaStoc.estimeazaZileRamase(lista);
        Map<Long, Double> orePeStoc = loturi == null ? Map.of() : loturi.estimeazaOreRamase(lista);
        return lista.stream().map(s -> {
            StocDto dto = StocDto.din(s);
            dto.setZileRamase(zilePeStoc.get(s.getId()));
            dto.setOreRamaseEstimat(orePeStoc.get(s.getId()));
            if (loturi != null && s.getResursa().estePerisabila()) {
                dto.setLoturi(loturi.loturiActive(s.getId()));
            }
            return dto;
        }).toList();
    }

    /** Nu se cazează mai multe persoane decât încap. */
    private void verificaCapacitatea(int ocupare, int capacitate) {
        if (ocupare > capacitate) {
            throw new AdapostPlinException("Ocuparea (" + ocupare + ") depășește capacitatea adăpostului ("
                    + capacitate + ").");
        }
    }

    private Adapost gaseste(Long id) {
        Adapost adapost = adaposturi.findById(id).orElseThrow(() -> new ResursaInexistentaException("Adăpost", id));
        if (scoping != null) {
            scoping.verificaAccesJudet(adapost.getJudet().getCod());
        }
        return adapost;
    }

    private Judet judet(String cod) {
        return judete.findByCod(cod.trim().toUpperCase())
                .orElseThrow(() -> new ResursaInexistentaException("Județ", cod));
    }
}
