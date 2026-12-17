package ro.upb.resq.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ro.upb.resq.model.entity.CerereAjutor;
import ro.upb.resq.model.entity.JurnalAudit;
import ro.upb.resq.model.entity.Misiune;
import ro.upb.resq.model.enums.NivelUrgenta;
import ro.upb.resq.model.enums.TipActiune;
import ro.upb.resq.repository.CerereAjutorRepository;
import ro.upb.resq.repository.JurnalAuditRepository;
import ro.upb.resq.repository.MisiuneRepository;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Construiește cronologia de tip time-lapse („Replay al crizei” — IMPLEMENTARE.md Etapa 8)
 * combinând cererile, misiunile și intrările din jurnalul de audit pentru redarea pe hartă.
 */
@Service
public class ReplayService {

    public record EvenimentReplayDto(
            int ordine,
            String tipEveniment,
            LocalDateTime moment,
            Long cerereId,
            String codUrmarire,
            String judetCod,
            NivelUrgenta nivelUrgenta,
            double latitudine,
            double longitudine,
            String titlu,
            String detalii) {}

    public record ReplayRezultatDto(
            Long incidentId,
            String judetCod,
            int totalEvenimente,
            LocalDateTime deLa,
            LocalDateTime panaLa,
            List<EvenimentReplayDto> evenimente) {}

    private final CerereAjutorRepository cereri;
    private final MisiuneRepository misiuni;
    private final JurnalAuditRepository audit;

    public ReplayService(CerereAjutorRepository cereri, MisiuneRepository misiuni, JurnalAuditRepository audit) {
        this.cereri = cereri;
        this.misiuni = misiuni;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public ReplayRezultatDto construiesteReplay(Long incidentId, String judetCod) {
        List<CerereAjutor> listaCereri = cereri.findAll().stream()
                .filter(c -> incidentId == null
                        || (c.getIncident() != null && incidentId.equals(c.getIncident().getId())))
                .filter(c -> judetCod == null || judetCod.isBlank()
                        || c.getJudet().getCod().equalsIgnoreCase(judetCod.trim()))
                .toList();

        Map<Long, CerereAjutor> cereriPeId = new HashMap<>();
        for (CerereAjutor c : listaCereri) {
            cereriPeId.put(c.getId(), c);
        }

        List<EvenimentReplayDto> brute = new ArrayList<>();

        // 1. Apariția fiecărei cereri pe hartă + rezolvarea ei
        for (CerereAjutor c : listaCereri) {
            brute.add(new EvenimentReplayDto(
                    0, "CERERE_APARUTA", c.getDataCreare(), c.getId(), c.getCodUrmarire(),
                    c.getJudet().getCod(), c.getNivelUrgenta(), c.getLatitudine(), c.getLongitudine(),
                    "Cerere nouă " + c.getCodUrmarire() + " (" + c.getNivelUrgenta() + ")",
                    c.getNrPersoane() + " pers. · " + c.getTipCerere()));
            if (c.getDataRezolvare() != null) {
                brute.add(new EvenimentReplayDto(
                        0, "CERERE_REZOLVATA", c.getDataRezolvare(), c.getId(), c.getCodUrmarire(),
                        c.getJudet().getCod(), c.getNivelUrgenta(), c.getLatitudine(), c.getLongitudine(),
                        "Cerere rezolvată " + c.getCodUrmarire(),
                        "Ajutor confirmat cu cod de 6 cifre"));
            }
        }

        // 2. Misiunile asociate (alocare + pornire livrare)
        Map<Long, Misiune> misiuniPeId = new HashMap<>();
        for (Misiune m : misiuni.findAll()) {
            CerereAjutor c = cereriPeId.get(m.getCerere().getId());
            if (c == null) continue;
            misiuniPeId.put(m.getId(), m);
            brute.add(new EvenimentReplayDto(
                    0, "MISIUNE_ALOCATA", m.getDataStart(), c.getId(), c.getCodUrmarire(),
                    c.getJudet().getCod(), c.getNivelUrgenta(), c.getLatitudine(), c.getLongitudine(),
                    "Misiune #" + m.getId() + " alocată (" + m.getVoluntar().getUtilizator().getNume() + ")",
                    "Plecare din " + m.getAdapost().getNume()));
        }

        // 3. Evenimente cheie din jurnalul de audit (pornire voluntar, forțare prag, revendicare ONG)
        for (JurnalAudit j : audit.findAllByOrderByIdAsc()) {
            if (j.getActiune() == TipActiune.PORNIRE_MISIUNE && j.getEntitateId() != null) {
                Misiune m = misiuniPeId.get(j.getEntitateId());
                if (m != null) {
                    CerereAjutor c = cereriPeId.get(m.getCerere().getId());
                    if (c != null) {
                        brute.add(new EvenimentReplayDto(
                                0, "VOLUNTAR_PORNIT", j.getData(), c.getId(), c.getCodUrmarire(),
                                c.getJudet().getCod(), c.getNivelUrgenta(), c.getLatitudine(), c.getLongitudine(),
                                "Voluntar pornit spre " + c.getCodUrmarire(),
                                "În livrare către destinație"));
                    }
                }
            }
        }

        brute.sort(Comparator.comparing(EvenimentReplayDto::moment));
        List<EvenimentReplayDto> ordonate = new ArrayList<>(brute.size());
        for (int i = 0; i < brute.size(); i++) {
            EvenimentReplayDto e = brute.get(i);
            ordonate.add(new EvenimentReplayDto(
                    i + 1, e.tipEveniment(), e.moment(), e.cerereId(), e.codUrmarire(),
                    e.judetCod(), e.nivelUrgenta(), e.latitudine(), e.longitudine(), e.titlu(), e.detalii()));
        }

        LocalDateTime deLa = ordonate.isEmpty() ? null : ordonate.get(0).moment();
        LocalDateTime panaLa = ordonate.isEmpty() ? null : ordonate.get(ordonate.size() - 1).moment();
        return new ReplayRezultatDto(incidentId, judetCod, ordonate.size(), deLa, panaLa, ordonate);
    }
}
