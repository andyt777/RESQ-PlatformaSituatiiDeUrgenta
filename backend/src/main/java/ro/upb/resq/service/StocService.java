package ro.upb.resq.service;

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
import ro.upb.resq.model.enums.TipMiscare;
import ro.upb.resq.repository.MiscareStocRepository;
import ro.upb.resq.repository.StocRepository;
import ro.upb.resq.security.UtilizatorCurent;

import java.util.List;

/**
 * Intrările și ieșirile de stoc. Tratează orice tip de Resursa la fel (polimorfism):
 * pragul și perisabilitatea vin din subclasa concretă, nu din if-uri aici.
 */
@Service
public class StocService {

    private final StocRepository stocuri;
    private final MiscareStocRepository miscari;
    private final UtilizatorCurent utilizatorCurent;

    public StocService(StocRepository stocuri, MiscareStocRepository miscari,
                       UtilizatorCurent utilizatorCurent) {
        this.stocuri = stocuri;
        this.miscari = miscari;
        this.utilizatorCurent = utilizatorCurent;
    }

    @Transactional
    public MiscareStocDto inregistreazaMiscare(Long stocId, MiscareStocRequest cerere) {
        Stoc stoc = stocuri.findByIdPentruActualizare(stocId)
                .orElseThrow(() -> new ResursaInexistentaException("Stoc", stocId));
        return MiscareStocDto.din(aplica(stoc, cerere.getTip(), cerere.getCantitate(), utilizatorCurent.obtine()));
    }

    /**
     * Aplică mișcarea pe un stoc deja blocat și o salvează. Folosită și de alocare (Etapa 3).
     * MANDATORY: trebuie apelată din tranzacția care a blocat stocul, altfel aruncă eroare
     * (fără blocare, două apeluri simultane ar pierde una dintre actualizări).
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public MiscareStoc aplica(Stoc stoc, TipMiscare tip, int cantitate, Utilizator responsabil) {
        if (tip == TipMiscare.IESIRE && !stoc.acopera(cantitate)) {
            throw new StocInsuficientException(stoc.getResursa().getNume(), stoc.getCantitate(), cantitate);
        }
        stoc.setCantitate(cantitateNoua(stoc, tip, cantitate));
        // Verificarea pragului și alertele STOC_SUB_PRAG se adaugă în Etapa 3.
        return miscari.save(new MiscareStoc(stoc, tip, cantitate, responsabil));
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
        if (!stocuri.existsById(stocId)) {
            throw new ResursaInexistentaException("Stoc", stocId);
        }
        return miscari.findIstoric(stocId).stream().map(MiscareStocDto::din).toList();
    }
}
