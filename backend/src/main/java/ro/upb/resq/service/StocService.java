package ro.upb.resq.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import ro.upb.resq.exception.ResursaInexistentaException;
import ro.upb.resq.exception.StocInsuficientException;
import ro.upb.resq.model.dto.MiscareStocDto;
import ro.upb.resq.model.dto.MiscareStocRequest;
import ro.upb.resq.model.entity.MiscareStoc;
import ro.upb.resq.model.entity.Stoc;
import ro.upb.resq.model.entity.Utilizator;
import ro.upb.resq.model.enums.TipActiune;
import ro.upb.resq.model.enums.TipMiscare;
import ro.upb.resq.repository.MiscareStocRepository;
import ro.upb.resq.repository.StocRepository;
import ro.upb.resq.security.UtilizatorCurent;

import java.time.LocalDate;
import java.util.List;

import static ro.upb.resq.service.AuditService.detalii;

/**
 * Intrările și ieșirile de stoc. Tratează orice tip de Resursa la fel (polimorfism):
 * pragul și perisabilitatea vin din subclasa concretă, nu din if-uri aici.
 */
@Service
public class StocService {

    private final StocRepository stocuri;
    private final MiscareStocRepository miscari;
    private final UtilizatorCurent utilizatorCurent;
    private final AuditService audit;
    private final AlertaService alerte;
    private final ScopingJudetService scoping;
    private final LotStocService loturi;

    @Autowired
    public StocService(StocRepository stocuri, MiscareStocRepository miscari, UtilizatorCurent utilizatorCurent,
                       AuditService audit, AlertaService alerte, ScopingJudetService scoping,
                       LotStocService loturi) {
        this.stocuri = stocuri;
        this.miscari = miscari;
        this.utilizatorCurent = utilizatorCurent;
        this.audit = audit;
        this.alerte = alerte;
        this.scoping = scoping;
        this.loturi = loturi;
    }

    StocService(StocRepository stocuri, MiscareStocRepository miscari, UtilizatorCurent utilizatorCurent,
                AuditService audit, AlertaService alerte) {
        this(stocuri, miscari, utilizatorCurent, audit, alerte, null, null);
    }

    @Transactional
    public MiscareStocDto inregistreazaMiscare(Long stocId, MiscareStocRequest cerere) {
        Stoc stoc = stocuri.findByIdPentruActualizare(stocId)
                .orElseThrow(() -> new ResursaInexistentaException("Stoc", stocId));
        if (scoping != null) {
            scoping.verificaAccesJudet(stoc.getAdapost().getJudet().getCod());
        }
        return MiscareStocDto.din(aplica(stoc, cerere.getTip(), cerere.getCantitate(),
                utilizatorCurent.obtine(), cerere.getDataExpirare()));
    }

    /**
     * Aplică mișcarea pe un stoc deja blocat, o salvează, aplică FEFO pe loturi, o trece în jurnal și verifică pragul.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public MiscareStoc aplica(Stoc stoc, TipMiscare tip, int cantitate, Utilizator responsabil) {
        return aplica(stoc, tip, cantitate, responsabil, null);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public MiscareStoc aplica(Stoc stoc, TipMiscare tip, int cantitate, Utilizator responsabil, LocalDate dataExpirare) {
        if (tip == TipMiscare.IESIRE && !stoc.acopera(cantitate)) {
            throw new StocInsuficientException(stoc.getResursa().getNume(), stoc.getCantitate(), cantitate);
        }
        int inainte = stoc.getCantitate();
        stoc.setCantitate(cantitateNoua(stoc, tip, cantitate));
        if (loturi != null && stoc.getResursa().estePerisabila()) {
            if (tip == TipMiscare.INTRARE) {
                loturi.inregistreazaIntrareLot(stoc, cantitate, dataExpirare);
            } else {
                loturi.consumaFefo(stoc, cantitate);
            }
        }
        MiscareStoc miscare = miscari.save(new MiscareStoc(stoc, tip, cantitate, responsabil));

        audit.inregistreaza(TipActiune.MISCARE_STOC, "Stoc", stoc.getId(), detalii(
                "tip", tip, "cantitate", cantitate, "resursa", stoc.getResursa().getNume(),
                "adapostId", stoc.getAdapost().getId(), "inainte", inainte, "dupa", stoc.getCantitate()));
        alerte.verificaPrag(stoc);
        return miscare;
    }

    /** addExact: o sumă care nu încape în int aruncă excepție în loc să devină negativă. */
    private static int cantitateNoua(Stoc stoc, TipMiscare tip, int cantitate) {
        if (tip == TipMiscare.IESIRE) {
            return stoc.getCantitate() - cantitate;
        }
        try {
            return Math.addExact(stoc.getCantitate(), cantitate);
        } catch (ArithmeticException depasire) {
            throw new StocInsuficientException("Cantitatea depășește limita maximă a unui stoc.");
        }
    }

    @Transactional(readOnly = true)
    public List<MiscareStocDto> istoric(Long stocId) {
        if (scoping != null) {
            Stoc stoc = stocuri.findById(stocId)
                    .orElseThrow(() -> new ResursaInexistentaException("Stoc", stocId));
            scoping.verificaAccesJudet(stoc.getAdapost().getJudet().getCod());
        } else if (!stocuri.existsById(stocId)) {
            throw new ResursaInexistentaException("Stoc", stocId);
        }
        return miscari.findIstoric(stocId).stream().map(MiscareStocDto::din).toList();
    }
}
