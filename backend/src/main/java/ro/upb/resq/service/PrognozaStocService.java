package ro.upb.resq.service;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ro.upb.resq.ml.MlClient;
import ro.upb.resq.ml.PredictieStocRezultatDto;
import ro.upb.resq.model.entity.MiscareStoc;
import ro.upb.resq.model.entity.Stoc;
import ro.upb.resq.model.enums.TipMiscare;
import ro.upb.resq.repository.MiscareStocRepository;
import ro.upb.resq.repository.StocRepository;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Calculează prognoza consumului de stoc prin serviciul ML (SPEC 6.7 & 8.2)
 * și generează alerte PROGNOZA_EPUIZARE când zileRamase < 2.
 */
@Service
public class PrognozaStocService {

    public static final double PRAG_ZILE_EPUIZARE = 2.0;
    private static final int ZILE_ISTORIC = 14;

    private final StocRepository stocuri;
    private final MiscareStocRepository miscari;
    private final MlClient mlClient;
    private final AlertaService alerte;
    private final Clock clock;

    public PrognozaStocService(StocRepository stocuri, MiscareStocRepository miscari,
                               MlClient mlClient, AlertaService alerte, Clock clock) {
        this.stocuri = stocuri;
        this.miscari = miscari;
        this.mlClient = mlClient;
        this.alerte = alerte;
        this.clock = clock;
    }

    /** Returnează map stocId -> zileRamase estimate de ML (gol dacă ML nu răspunde). */
    @Transactional(readOnly = true)
    public Map<Long, Double> estimeazaZileRamase(List<Stoc> listaStocuri) {
        if (listaStocuri == null || listaStocuri.isEmpty()) {
            return Map.of();
        }
        LocalDate azi = LocalDate.now(clock);
        LocalDateTime deLa = azi.minusDays(ZILE_ISTORIC - 1).atStartOfDay();
        List<Long> stocIds = listaStocuri.stream().map(Stoc::getId).toList();
        Map<Long, double[]> istoricPeStoc = construiesteIstoric(stocIds, deLa, azi);

        int ziSaptamana = azi.getDayOfWeek().getValue() - 1; // 0 = luni .. 6 = duminică
        List<Map<String, Object>> intrari = new ArrayList<>();
        for (Stoc stoc : listaStocuri) {
            double[] zilnic = istoricPeStoc.getOrDefault(stoc.getId(), new double[ZILE_ISTORIC]);
            List<Double> listaZilnica = new ArrayList<>(ZILE_ISTORIC);
            for (double v : zilnic) {
                listaZilnica.add(v);
            }
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("stocId", stoc.getId());
            item.put("adapostId", stoc.getAdapost().getId());
            item.put("resursaTip", stoc.getResursa().getTip());
            item.put("cantitateCurenta", stoc.getCantitate());
            item.put("ocupareCurenta", stoc.getAdapost().getOcupare());
            item.put("istoricIesiri14Zile", listaZilnica);
            item.put("ziSaptamana", ziSaptamana);
            intrari.add(item);
        }

        Map<Long, Double> rezultat = new HashMap<>();
        for (PredictieStocRezultatDto p : mlClient.prognozeazaStocuri(intrari)) {
            if (p.getStocId() != null) {
                rezultat.put(p.getStocId(), p.getZileRamase());
            }
        }
        return rezultat;
    }

    /** Job programat o dată pe oră (SPEC 6.7): creează alerte PROGNOZA_EPUIZARE dacă zileRamase < 2. */
    @Scheduled(fixedDelayString = "PT1H", initialDelayString = "PT2M")
    @Transactional
    public void verificaPrognozeSiGenereazaAlerte() {
        List<Stoc> toate = stocuri.findToateCuDetalii();
        if (toate.isEmpty()) {
            return;
        }
        Map<Long, Double> prognoze = estimeazaZileRamase(toate);
        for (Stoc stoc : toate) {
            Double zile = prognoze.get(stoc.getId());
            if (zile != null && zile < PRAG_ZILE_EPUIZARE) {
                alerte.prognozaEpuizare(stoc, zile);
            }
        }
    }

    private Map<Long, double[]> construiesteIstoric(List<Long> stocIds, LocalDateTime deLa, LocalDate azi) {
        Map<Long, double[]> rezultat = new HashMap<>();
        List<MiscareStoc> iesiri = miscari.findIesiriDupa(stocIds, TipMiscare.IESIRE, deLa);
        for (MiscareStoc m : iesiri) {
            long zileInUrma = ChronoUnit.DAYS.between(m.getData().toLocalDate(), azi);
            if (zileInUrma >= 0 && zileInUrma < ZILE_ISTORIC) {
                int idx = (int) (ZILE_ISTORIC - 1 - zileInUrma);
                rezultat.computeIfAbsent(m.getStoc().getId(), id -> new double[ZILE_ISTORIC])[idx] += m.getCantitate();
            }
        }
        return rezultat;
    }
}
