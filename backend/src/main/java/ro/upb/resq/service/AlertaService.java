package ro.upb.resq.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import ro.upb.resq.exception.ResursaInexistentaException;
import ro.upb.resq.model.dto.AlertaDto;
import ro.upb.resq.model.entity.Alerta;
import ro.upb.resq.model.entity.Misiune;
import ro.upb.resq.model.entity.Stoc;
import ro.upb.resq.model.enums.TipAlerta;
import ro.upb.resq.repository.AlertaRepository;

import java.util.List;

@Service
public class AlertaService {

    private final AlertaRepository alerte;

    public AlertaService(AlertaRepository alerte) {
        this.alerte = alerte;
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
        alerte.save(new Alerta(stoc, TipAlerta.STOC_SUB_PRAG, mesaj));
    }

    /** Jobul orar de prognoză: alertă PROGNOZA_EPUIZARE când zileRamase < 2, fără dubluri necitite. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void prognozaEpuizare(Stoc stoc, double zileRamase) {
        if (alerte.existsByStocIdAndTipAndCititaFalse(stoc.getId(), TipAlerta.PROGNOZA_EPUIZARE)) {
            return;
        }
        String mesaj = "Prognoză epuizare: %s în %s mai ajunge aproximativ %.1f zile.".formatted(
                stoc.getResursa().getNume(), stoc.getAdapost().getNume(), zileRamase);
        alerte.save(new Alerta(stoc, TipAlerta.PROGNOZA_EPUIZARE, mesaj, zileRamase));
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void misiuneBlocata(Misiune misiune) {
        String mesaj = "Misiunea #%d (cererea %s) a fost blocată după prea multe coduri de confirmare greșite."
                .formatted(misiune.getId(), misiune.getCerere().getCodUrmarire());
        alerte.save(new Alerta(misiune, TipAlerta.MISIUNE_BLOCATA, mesaj));
    }

    /** Alertele unei misiuni deblocate sau finalizate nu mai cer atenție. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void marcheazaCititeAleMisiunii(Long misiuneId) {
        alerte.findByMisiuneIdAndCititaFalse(misiuneId).forEach(Alerta::marcheazaCitita);
    }

    @Transactional(readOnly = true)
    public List<AlertaDto> necitite() {
        return alerte.findNecitite().stream().map(AlertaDto::din).toList();
    }

    @Transactional
    public AlertaDto marcheazaCitita(Long id) {
        Alerta alerta = alerte.findById(id).orElseThrow(() -> new ResursaInexistentaException("Alertă", id));
        alerta.marcheazaCitita();
        return AlertaDto.din(alerta);
    }
}
