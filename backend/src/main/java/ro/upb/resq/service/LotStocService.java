package ro.upb.resq.service;

import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import ro.upb.resq.model.dto.LotStocDto;
import ro.upb.resq.model.entity.LotStoc;
import ro.upb.resq.model.entity.MiscareStoc;
import ro.upb.resq.model.entity.Stoc;
import ro.upb.resq.model.enums.TipMiscare;
import ro.upb.resq.repository.LotStocRepository;
import ro.upb.resq.repository.MiscareStocRepository;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;

/**
 * Gestionarea loturilor perisabile prin algoritmul FEFO (First Expired, First Out — PriorityQueue
 * cu Comparator după data de expirare) și estimarea deterministă în ore a epuizării stocului
 * din rata ieșirilor recente, fără ML (IMPLEMENTARE.md — Etapa 3).
 */
@Service
public class LotStocService {

    /** Loturile care expiră în cel mult 7 zile declanșează alertă LOT_EXPIRA_CURAND. */
    public static final int ZILE_PRAG_EXPIRARE = 7;
    /** Fereastra recentă (ore) folosită la calculul ratei de consum fără ML. */
    public static final int FEREASTRA_ORE_CONSUM = 72;
    private static final DateTimeFormatter FORMAT_LOT = DateTimeFormatter.ofPattern("yyyyMMdd");

    private final LotStocRepository loturi;
    private final MiscareStocRepository miscari;
    private final AlertaService alerte;
    private final Clock clock;

    public LotStocService(LotStocRepository loturi, MiscareStocRepository miscari,
                          AlertaService alerte, Clock clock) {
        this.loturi = loturi;
        this.miscari = miscari;
        this.alerte = alerte;
        this.clock = clock;
    }

    /** Adaugă un lot nou pentru o intrare de stoc perisabil. */
    @Transactional(propagation = Propagation.MANDATORY)
    public LotStoc inregistreazaIntrareLot(Stoc stoc, int cantitate, LocalDate dataExpirare) {
        if (!stoc.getResursa().estePerisabila() || cantitate <= 0) {
            return null;
        }
        LocalDate azi = LocalDate.now(clock);
        LocalDate expirare = dataExpirare != null
                ? dataExpirare
                : (stoc.getResursa().getDataExpirare() != null
                ? stoc.getResursa().getDataExpirare()
                : azi.plusDays(30));
        String codLot = "LOT-" + FORMAT_LOT.format(expirare) + "-" + stoc.getId();
        LotStoc salvat = loturi.save(new LotStoc(stoc, codLot, cantitate, expirare));
        if (salvat.expiraInCurand(azi, ZILE_PRAG_EXPIRARE)) {
            alerte.lotExpiraCurand(salvat);
        }
        return salvat;
    }

    /**
     * Consumă cantitatea cerută folosind algoritmul FEFO (First Expired, First Out):
     * toate loturile active ale stocului intră într-un {@link PriorityQueue} ordonat după
     * {@code dataExpirare} crescător (apoi {@code id}), iar ieșirea scade întâi loturile
     * care expiră cel mai curând.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public int consumaFefo(Stoc stoc, int cantitateCeruta) {
        if (!stoc.getResursa().estePerisabila() || cantitateCeruta <= 0) {
            return 0;
        }
        List<LotStoc> active = loturi.findByStocIdAndCantitateGreaterThanOrderByDataExpirareAscIdAsc(stoc.getId(), 0);
        if (active.isEmpty()) {
            return 0;
        }
        PriorityQueue<LotStoc> coadaFefo = new PriorityQueue<>(
                Comparator.comparing(LotStoc::getDataExpirare).thenComparing(LotStoc::getId));
        coadaFefo.addAll(active);

        int ramas = cantitateCeruta;
        int consumatTotal = 0;
        while (ramas > 0 && !coadaFefo.isEmpty()) {
            LotStoc celMaiAproape = coadaFefo.poll();
            int luat = celMaiAproape.consuma(ramas);
            ramas -= luat;
            consumatTotal += luat;
        }
        return consumatTotal;
    }

    @Transactional(readOnly = true)
    public List<LotStocDto> loturiActive(Long stocId) {
        LocalDate azi = LocalDate.now(clock);
        return loturi.findByStocIdAndCantitateGreaterThanOrderByDataExpirareAscIdAsc(stocId, 0).stream()
                .map(l -> LotStocDto.din(l, azi, ZILE_PRAG_EXPIRARE))
                .toList();
    }

    /**
     * Estimare deterministă a orelor rămase până la epuizare (fără ML, rezervă automată când ML e oprit),
     * calculată din rata medie orară a ieșirilor recente (ultimele 72 de ore).
     */
    @Transactional(readOnly = true)
    public Map<Long, Double> estimeazaOreRamase(List<Stoc> listaStocuri) {
        if (listaStocuri == null || listaStocuri.isEmpty()) {
            return Map.of();
        }
        LocalDateTime acum = LocalDateTime.now(clock);
        LocalDateTime deLa = acum.minusHours(FEREASTRA_ORE_CONSUM);
        List<Long> ids = listaStocuri.stream().map(Stoc::getId).toList();
        List<MiscareStoc> iesiri = miscari.findIesiriDupa(ids, TipMiscare.IESIRE, deLa);

        Map<Long, Long> totalPeStoc = new HashMap<>();
        Map<Long, LocalDateTime> primaIesirePeStoc = new HashMap<>();
        for (MiscareStoc m : iesiri) {
            Long sid = m.getStoc().getId();
            totalPeStoc.merge(sid, (long) m.getCantitate(), Long::sum);
            primaIesirePeStoc.merge(sid, m.getData(), (a, b) -> a.isBefore(b) ? a : b);
        }

        Map<Long, Double> rezultat = new HashMap<>();
        for (Stoc stoc : listaStocuri) {
            long totalIesit = totalPeStoc.getOrDefault(stoc.getId(), 0L);
            if (totalIesit <= 0) {
                continue;
            }
            if (stoc.getCantitate() <= 0) {
                rezultat.put(stoc.getId(), 0.0);
                continue;
            }
            LocalDateTime prima = primaIesirePeStoc.get(stoc.getId());
            // Fereastra efectivă în ore (cel puțin 1 oră, cel mult 72 de ore)
            double oreFereastra = Math.clamp(
                    Duration.between(prima, acum).toMinutes() / 60.0,
                    1.0,
                    (double) FEREASTRA_ORE_CONSUM);
            double rataPeOra = totalIesit / oreFereastra;
            double oreRamase = stoc.getCantitate() / rataPeOra;
            rezultat.put(stoc.getId(), Math.round(oreRamase * 10.0) / 10.0);
        }
        return rezultat;
    }

    /** Job programat cu ShedLock: emite alerte LOT_EXPIRA_CURAND pentru loturile ce expiră în <= 7 zile. */
    @Scheduled(cron = "0 15 * * * *")
    @SchedulerLock(name = "verificareLoturiExpirare", lockAtLeastFor = "1m", lockAtMostFor = "5m")
    @Transactional
    public void ruleazaVerificareLoturi() {
        verificaLoturiCareExpira();
    }

    @Transactional
    public int verificaLoturiCareExpira() {
        LocalDate azi = LocalDate.now(clock);
        List<LotStoc> inCurand = loturi.findCareExpiraInCurand(azi, azi.plusDays(ZILE_PRAG_EXPIRARE));
        inCurand.forEach(alerte::lotExpiraCurand);
        return inCurand.size();
    }
}
