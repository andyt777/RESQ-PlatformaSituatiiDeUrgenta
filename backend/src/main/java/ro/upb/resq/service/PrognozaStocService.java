package ro.upb.resq.service;

import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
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
 * și generează alerte PROGNOZA_EPUIZARE când zileRamase &lt; 2.
 *
 * <p>Apelul HTTP către ML NU se face într-o tranzacție: o tranzacție deschisă ar ține ocupată
 * o conexiune din pool (și eventuale blocări) cât timp așteptăm rețeaua.
 */
@Service
public class PrognozaStocService {

    public static final double PRAG_ZILE_EPUIZARE = 2.0;
    private static final int ZILE_ISTORIC = 14;
    /** Limita serviciului ML pentru un lot (contract: stocuri &lt;= 2000). */
    static final int LOT_MAXIM_ML = 2000;

    private final StocRepository stocuri;
    private final MiscareStocRepository miscari;
    private final MlClient mlClient;
    private final AlertaService alerte;
    private final TransactionTemplate tranzactie;
    private final TransactionTemplate citire;
    private final Clock clock;

    public PrognozaStocService(StocRepository stocuri, MiscareStocRepository miscari, MlClient mlClient,
                               AlertaService alerte, PlatformTransactionManager transactionManager, Clock clock) {
        this.stocuri = stocuri;
        this.miscari = miscari;
        this.mlClient = mlClient;
        this.alerte = alerte;
        this.tranzactie = new TransactionTemplate(transactionManager);
        this.citire = new TransactionTemplate(transactionManager);
        this.citire.setReadOnly(true);
        this.clock = clock;
    }

    /**
     * Returnează map stocId -&gt; zileRamase estimate de ML. Stocurile fără prognoză (ML oprit,
     * istoric doar cu zerouri, răspuns null) lipsesc din map.
     *
     * <p>Nu se apelează din interiorul unei tranzacții. Stocurile primite trebuie să aibă resursa
     * și adăpostul deja încărcate (ex. {@link StocRepository#findToateCuDetalii()}).
     */
    public Map<Long, Double> estimeazaZileRamase(List<Stoc> listaStocuri) {
        if (listaStocuri == null || listaStocuri.isEmpty()) {
            return Map.of();
        }
        LocalDate azi = LocalDate.now(clock);
        List<Long> stocIds = listaStocuri.stream().map(Stoc::getId).toList();
        // Tranzacție scurtă, doar pentru citire: m.getStoc().getId() are nevoie de sesiune deschisă.
        Map<Long, double[]> istoricPeStoc = citire.execute(status -> construiesteIstoric(stocIds, azi));

        int ziSaptamana = azi.getDayOfWeek().getValue() - 1; // 0 = luni .. 6 = duminică
        List<Map<String, Object>> intrari = new ArrayList<>();
        for (Stoc stoc : listaStocuri) {
            double[] zilnic = istoricPeStoc.get(stoc.getId());
            if (zilnic == null) {
                // Nicio ieșire în ultimele 14 zile complete: nu există consum din care să prognozăm.
                continue;
            }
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
        for (int de = 0; de < intrari.size(); de += LOT_MAXIM_ML) {
            List<Map<String, Object>> lot = intrari.subList(de, Math.min(intrari.size(), de + LOT_MAXIM_ML));
            for (PredictieStocRezultatDto p : mlClient.prognozeazaStocuri(lot)) {
                if (p.getStocId() != null && p.arePrognoza()) {
                    rezultat.put(p.getStocId(), p.getZileRamase());
                }
            }
        }
        return rezultat;
    }

    /**
     * Job programat o dată pe oră (SPEC 6.7): creează alerte PROGNOZA_EPUIZARE dacă zileRamase &lt; 2.
     * Citirea și scrierea sunt tranzacții scurte; apelul ML se face între ele, fără tranzacție.
     */
    @Scheduled(fixedDelayString = "PT1H", initialDelayString = "PT2M")
    @SchedulerLock(name = "prognozaStocAlerte", lockAtLeastFor = "1m", lockAtMostFor = "10m")
    public void verificaPrognozeSiGenereazaAlerte() {
        List<Stoc> toate = stocuri.findToateCuDetalii(); // join fetch pe resursă și adăpost
        if (toate.isEmpty()) {
            return;
        }
        Map<Long, Double> prognoze = estimeazaZileRamase(toate);
        List<Stoc> deAlertat = toate.stream()
                .filter(s -> {
                    Double zile = prognoze.get(s.getId());
                    return zile != null && zile < PRAG_ZILE_EPUIZARE;
                })
                .toList();
        if (deAlertat.isEmpty()) {
            return;
        }
        // Stocurile sunt detașate, dar au resursa și adăpostul încărcate; alerta le referă doar prin id.
        tranzactie.executeWithoutResult(status ->
                deAlertat.forEach(stoc -> alerte.prognozaEpuizare(stoc, prognoze.get(stoc.getId()))));
    }

    /**
     * Ieșirile pe ultimele 14 zile COMPLETE (de la azi-14 până ieri inclusiv). Ziua curentă e
     * parțială și ar trage în jos media, deci nu intră în istoric. Indexul 13 = ieri.
     */
    private Map<Long, double[]> construiesteIstoric(List<Long> stocIds, LocalDate azi) {
        LocalDateTime deLa = azi.minusDays(ZILE_ISTORIC).atStartOfDay();
        Map<Long, double[]> rezultat = new HashMap<>();
        List<MiscareStoc> iesiri = miscari.findIesiriDupa(stocIds, TipMiscare.IESIRE, deLa);
        for (MiscareStoc m : iesiri) {
            long zileInUrma = ChronoUnit.DAYS.between(m.getData().toLocalDate(), azi);
            if (zileInUrma >= 1 && zileInUrma <= ZILE_ISTORIC && m.getCantitate() > 0) {
                int idx = (int) (ZILE_ISTORIC - zileInUrma);
                rezultat.computeIfAbsent(m.getStoc().getId(), id -> new double[ZILE_ISTORIC])[idx] += m.getCantitate();
            }
        }
        return rezultat;
    }
}
