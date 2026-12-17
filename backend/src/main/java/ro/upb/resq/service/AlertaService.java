package ro.upb.resq.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import ro.upb.resq.exception.ResursaInexistentaException;
import ro.upb.resq.model.dto.AlertaDto;
import ro.upb.resq.model.entity.Alerta;
import ro.upb.resq.model.entity.LotStoc;
import ro.upb.resq.model.entity.Misiune;
import ro.upb.resq.model.entity.Stoc;
import ro.upb.resq.model.enums.TipAlerta;
import ro.upb.resq.repository.AlertaRepository;

import java.util.List;
import java.util.Set;

@Service
public class AlertaService {

    private final AlertaRepository alerte;
    private final ScopingJudetService scoping;
    private final EvenimenteSseService sse;

    @Autowired
    public AlertaService(AlertaRepository alerte, ScopingJudetService scoping, EvenimenteSseService sse) {
        this.alerte = alerte;
        this.scoping = scoping;
        this.sse = sse;
    }

    AlertaService(AlertaRepository alerte) {
        this(alerte, null, null);
    }

    /**
     * După fiecare mișcare de stoc: dacă stocul a scăzut sub pragul resursei, se creează o alertă.
     * Nu se dublează: dacă există deja una necitită pentru același stoc, nu se mai creează alta.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void verificaPrag(Stoc stoc) {
        if (!stoc.esteSubPrag() || alerte.existsByStocIdAndTipAndCititaFalse(stoc.getId(), TipAlerta.STOC_SUB_PRAG)) {
            return;
        }
        String mesaj = "Stoc sub prag: %s în %s — %d %s (prag %d).".formatted(
                stoc.getResursa().getNume(), stoc.getAdapost().getNume(), stoc.getCantitate(),
                stoc.getResursa().getUnitateMasura(), stoc.getResursa().getPragAlerta());
        Alerta salvata = alerte.save(new Alerta(stoc, TipAlerta.STOC_SUB_PRAG, mesaj));
        emiteSse(salvata);
    }

    /** Jobul orar de prognoză: alertă PROGNOZA_EPUIZARE când zileRamase < 2, fără dubluri necitite. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void prognozaEpuizare(Stoc stoc, double zileRamase) {
        if (alerte.existsByStocIdAndTipAndCititaFalse(stoc.getId(), TipAlerta.PROGNOZA_EPUIZARE)) {
            return;
        }
        String mesaj = "Prognoză epuizare: %s în %s mai ajunge aproximativ %.1f zile.".formatted(
                stoc.getResursa().getNume(), stoc.getAdapost().getNume(), zileRamase);
        Alerta salvata = alerte.save(new Alerta(stoc, TipAlerta.PROGNOZA_EPUIZARE, mesaj, zileRamase));
        emiteSse(salvata);
    }

    /** Alertă FEFO pentru loturile perisabile care expiră în curând (fără dubluri necitite pe același stoc). */
    @Transactional(propagation = Propagation.MANDATORY)
    public void lotExpiraCurand(LotStoc lot) {
        Stoc stoc = lot.getStoc();
        if (alerte.existsByStocIdAndTipAndCititaFalse(stoc.getId(), TipAlerta.LOT_EXPIRA_CURAND)) {
            return;
        }
        String mesaj = "Lot aproape de expirare (%s): %s în %s — %d %s expiră la %s.".formatted(
                lot.getCodLot(), stoc.getResursa().getNume(), stoc.getAdapost().getNume(),
                lot.getCantitate(), stoc.getResursa().getUnitateMasura(), lot.getDataExpirare());
        Alerta salvata = alerte.save(new Alerta(stoc, TipAlerta.LOT_EXPIRA_CURAND, mesaj));
        emiteSse(salvata);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void misiuneBlocata(Misiune misiune) {
        String mesaj = "Misiunea #%d (cererea %s) a fost blocată după prea multe coduri de confirmare greșite."
                .formatted(misiune.getId(), misiune.getCerere().getCodUrmarire());
        Alerta salvata = alerte.save(new Alerta(misiune, TipAlerta.MISIUNE_BLOCATA, mesaj));
        emiteSse(salvata);
    }

    private void emiteSse(Alerta alerta) {
        if (sse != null) {
            sse.publica("ALERTA_NOUA", judetulAlertei(alerta), alerta.getId(), alerta.getMesaj());
        }
    }

    /** Alertele unei misiuni deblocate sau finalizate nu mai cer atenție. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void marcheazaCititeAleMisiunii(Long misiuneId) {
        alerte.findByMisiuneIdAndCititaFalse(misiuneId).forEach(Alerta::marcheazaCitita);
    }

    @Transactional(readOnly = true)
    public List<AlertaDto> necitite() {
        Set<String> permise = scoping == null ? null : scoping.judetePermise();
        if (permise != null && permise.isEmpty()) {
            return List.of();
        }
        return alerte.findNecitite().stream()
                .filter(a -> ScopingJudetService.permiteCod(permise, judetulAlertei(a)))
                .map(AlertaDto::din)
                .toList();
    }

    @Transactional
    public AlertaDto marcheazaCitita(Long id) {
        Alerta alerta = alerte.findById(id).orElseThrow(() -> new ResursaInexistentaException("Alertă", id));
        if (scoping != null) {
            String judet = judetulAlertei(alerta);
            if (judet != null) {
                scoping.verificaAccesJudet(judet);
            }
        }
        alerta.marcheazaCitita();
        return AlertaDto.din(alerta);
    }

    private static String judetulAlertei(Alerta alerta) {
        if (alerta.getStoc() != null && alerta.getStoc().getAdapost() != null) {
            return alerta.getStoc().getAdapost().getJudet().getCod();
        }
        if (alerta.getMisiune() != null && alerta.getMisiune().getCerere() != null) {
            return alerta.getMisiune().getCerere().getJudet().getCod();
        }
        return null;
    }
}
