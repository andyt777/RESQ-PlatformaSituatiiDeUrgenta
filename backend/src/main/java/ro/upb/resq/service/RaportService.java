package ro.upb.resq.service;

import jakarta.validation.ValidationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ro.upb.resq.exception.ResursaInexistentaException;
import ro.upb.resq.model.dto.OcupareAdapostDto;
import ro.upb.resq.model.dto.RaportDto;
import ro.upb.resq.model.dto.ResursaDistribuitaDto;
import ro.upb.resq.model.entity.Adapost;
import ro.upb.resq.model.entity.CerereAjutor;
import ro.upb.resq.model.entity.Judet;
import ro.upb.resq.model.entity.MiscareStoc;
import ro.upb.resq.model.entity.Raportabil;
import ro.upb.resq.model.entity.Resursa;
import ro.upb.resq.model.entity.Stoc;
import ro.upb.resq.model.enums.NivelUrgenta;
import ro.upb.resq.model.enums.StatusCerere;
import ro.upb.resq.model.enums.TipMiscare;
import ro.upb.resq.repository.AdapostRepository;
import ro.upb.resq.repository.CerereAjutorRepository;
import ro.upb.resq.repository.JudetRepository;
import ro.upb.resq.repository.MiscareStocRepository;
import ro.upb.resq.repository.StocRepository;

import java.io.BufferedWriter;
import java.io.IOException;
import java.io.StringWriter;
import java.io.UncheckedIOException;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Generează rapoarte operaționale pe județ și perioadă și exportul CSV manual cu BufferedWriter
 * și DateTimeFormatter, fără biblioteci externe (SPEC 6.9 & 12).
 */
@Service
public class RaportService {

    private static final DateTimeFormatter FORMAT_DATA = DateTimeFormatter.ofPattern("dd.MM.yyyy");
    private static final DateTimeFormatter FORMAT_DATA_ORA = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm");
    private static final int ZILE_IMPLICITE = 30;

    private final CerereAjutorRepository cereri;
    private final MiscareStocRepository miscari;
    private final AdapostRepository adaposturi;
    private final StocRepository stocuri;
    private final JudetRepository judete;
    private final Clock clock;

    public RaportService(CerereAjutorRepository cereri, MiscareStocRepository miscari,
                         AdapostRepository adaposturi, StocRepository stocuri,
                         JudetRepository judete, Clock clock) {
        this.cereri = cereri;
        this.miscari = miscari;
        this.adaposturi = adaposturi;
        this.stocuri = stocuri;
        this.judete = judete;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public RaportDto genereaza(String judetCod, LocalDate de, LocalDate pana) {
        LocalDate azi = LocalDate.now(clock);
        LocalDate dataPana = pana == null ? azi : pana;
        LocalDate dataDe = de == null ? dataPana.minusDays(ZILE_IMPLICITE) : de;
        if (dataDe.isAfter(dataPana)) {
            throw new ValidationException("Data de început nu poate fi după data de sfârșit.");
        }

        String codNormalizat = null;
        String judetNume = "Toate județele";
        if (judetCod != null && !judetCod.isBlank()) {
            final String codCautat = judetCod.strip().toUpperCase(Locale.ROOT);
            codNormalizat = codCautat;
            Judet judet = judete.findByCod(codCautat)
                    .orElseThrow(() -> new ResursaInexistentaException("Județ", codCautat));
            judetNume = judet.getNume();
        }

        LocalDateTime inceput = dataDe.atStartOfDay();
        LocalDateTime sfarsitExclusiv = dataPana.plusDays(1).atStartOfDay();

        List<CerereAjutor> listaCereri = cereri.findPentruRaport(codNormalizat, inceput, sfarsitExclusiv);
        List<MiscareStoc> iesiri = miscari.findIesiriPentruRaport(
                TipMiscare.IESIRE, codNormalizat, inceput, sfarsitExclusiv);
        List<Adapost> listaAdaposturi = codNormalizat == null
                ? adaposturi.findToateCuJudet()
                : adaposturi.findDinJudet(codNormalizat);

        // Polimorfism prin interfața Raportabil: numărăm toate elementele raportabile incluse
        List<Raportabil> elementeRaportabile = new ArrayList<>();
        elementeRaportabile.addAll(listaCereri);
        elementeRaportabile.addAll(iesiri);
        elementeRaportabile.addAll(listaAdaposturi);

        RaportDto dto = new RaportDto();
        dto.setJudetCod(codNormalizat == null ? "TOATE" : codNormalizat);
        dto.setJudetNume(judetNume);
        dto.setDe(dataDe);
        dto.setPana(dataPana);
        dto.setCereriPrimite(listaCereri.size());
        dto.setTotalElementeRaportate(elementeRaportabile.size());

        // Cereri pe nivel și timp mediu de rezolvare cu java.time.Duration
        Map<NivelUrgenta, Long> peNivel = new LinkedHashMap<>();
        for (NivelUrgenta n : NivelUrgenta.values()) {
            peNivel.put(n, 0L);
        }
        long rezolvate = 0;
        long totalMinuteRezolvare = 0;
        for (CerereAjutor c : listaCereri) {
            peNivel.merge(c.getNivelUrgenta(), 1L, Long::sum);
            if (c.getStatus() == StatusCerere.REZOLVATA) {
                rezolvate++;
                if (c.getDataRezolvare() != null) {
                    long min = Math.max(0, Duration.between(c.getDataCreare(), c.getDataRezolvare()).toMinutes());
                    totalMinuteRezolvare += min;
                }
            }
        }
        dto.setCereriPeNivel(peNivel);
        dto.setCereriRezolvate(rezolvate);
        dto.setTimpMediuRezolvareMinute(
                rezolvate == 0 ? null : Math.round((totalMinuteRezolvare * 10.0) / rezolvate) / 10.0);

        dto.setResurseDistribuite(calculeazaResurseDistribuite(iesiri));
        dto.setAdaposturi(listaAdaposturi.stream()
                .sorted(Comparator.comparing(Adapost::getNume))
                .map(OcupareAdapostDto::din)
                .toList());
        dto.setGradMediuOcupare(calculeazaGradMediuOcupare(listaAdaposturi));
        dto.setStocuriPeJudete(calculeazaStocuriPeJudete(codNormalizat));
        return dto;
    }

    /** Exportă raportul ca CSV, scris manual cu BufferedWriter și DateTimeFormatter (SPEC 6.9 & 12). */
    @Transactional(readOnly = true)
    public String exportaCsv(String judetCod, LocalDate de, LocalDate pana) {
        RaportDto raport = genereaza(judetCod, de, pana);
        return scrieCsv(raport, LocalDateTime.now(clock));
    }

    /** Metodă separată (testabilă direct) pentru generarea conținutului CSV cu BufferedWriter. */
    static String scrieCsv(RaportDto raport, LocalDateTime generatLa) {
        StringWriter sw = new StringWriter();
        try (BufferedWriter writer = new BufferedWriter(sw)) {
            writer.write("Sectiune,Indicator,Valoare,Detalii");
            writer.newLine();

            scrieLinie(writer, "Sumar", "Judet", raport.getJudetNume() + " (" + raport.getJudetCod() + ")", "");
            scrieLinie(writer, "Sumar", "Perioada",
                    FORMAT_DATA.format(raport.getDe()) + " - " + FORMAT_DATA.format(raport.getPana()), "");
            scrieLinie(writer, "Sumar", "Generat la", FORMAT_DATA_ORA.format(generatLa), "");
            scrieLinie(writer, "Sumar", "Cereri primite", String.valueOf(raport.getCereriPrimite()), "");
            scrieLinie(writer, "Sumar", "Cereri rezolvate", String.valueOf(raport.getCereriRezolvate()), "");
            scrieLinie(writer, "Sumar", "Timp mediu rezolvare (minute)",
                    raport.getTimpMediuRezolvareMinute() == null ? "N/A" : String.valueOf(raport.getTimpMediuRezolvareMinute()),
                    "");
            scrieLinie(writer, "Sumar", "Grad mediu ocupare adaposturi (%)",
                    String.format(Locale.ROOT, "%.1f", raport.getGradMediuOcupare() * 100.0), "");

            for (Map.Entry<NivelUrgenta, Long> intrare : raport.getCereriPeNivel().entrySet()) {
                scrieLinie(writer, "Cereri pe nivel", intrare.getKey().name(), String.valueOf(intrare.getValue()), "");
            }

            for (ResursaDistribuitaDto r : raport.getResurseDistribuite()) {
                scrieLinie(writer, "Resurse distribuite", r.getResursaNume(),
                        String.valueOf(r.getCantitateDistribuita()), r.getUnitateMasura() + " (" + r.getTipResursa() + ")");
            }

            for (OcupareAdapostDto a : raport.getAdaposturi()) {
                scrieLinie(writer, "Adaposturi", a.getNume(),
                        a.getOcupare() + "/" + a.getCapacitate(),
                        String.format(Locale.ROOT, "%.1f%% (%s)", a.getGradOcupare() * 100.0, a.getJudetCod()));
            }

            for (Map.Entry<String, Integer> stocJudet : raport.getStocuriPeJudete().entrySet()) {
                scrieLinie(writer, "Stocuri totale pe judet", stocJudet.getKey(),
                        String.valueOf(stocJudet.getValue()), "unitati cumulate");
            }

            writer.flush();
        } catch (IOException ex) {
            throw new UncheckedIOException("Nu s-a putut genera exportul CSV.", ex);
        }
        return sw.toString();
    }

    /** HashMap pentru agregarea stocurilor curente pe județe (SPEC 12). */
    private Map<String, Integer> calculeazaStocuriPeJudete(String judetCod) {
        Map<String, Integer> stocuriPeJudet = new HashMap<>();
        for (Stoc s : stocuri.findToateCuDetalii()) {
            String cod = s.getAdapost().getJudet().getCod();
            if (judetCod == null || cod.equalsIgnoreCase(judetCod)) {
                stocuriPeJudet.merge(cod, s.getCantitate(), Integer::sum);
            }
        }
        Map<String, Integer> ordonat = new LinkedHashMap<>();
        stocuriPeJudet.entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .forEach(e -> ordonat.put(e.getKey(), e.getValue()));
        return ordonat;
    }

    private static List<ResursaDistribuitaDto> calculeazaResurseDistribuite(List<MiscareStoc> iesiri) {
        Map<Long, Resursa> resurseDupaId = new LinkedHashMap<>();
        Map<Long, Integer> totaluri = new HashMap<>();
        for (MiscareStoc m : iesiri) {
            Resursa res = m.getStoc().getResursa();
            resurseDupaId.putIfAbsent(res.getId(), res);
            totaluri.merge(res.getId(), m.getCantitate(), Integer::sum);
        }
        return resurseDupaId.values().stream()
                .map(r -> new ResursaDistribuitaDto(
                        r.getId(), r.getNume(), r.getTip(), r.getUnitateMasura(), totaluri.getOrDefault(r.getId(), 0)))
                .sorted(Comparator.comparingInt(ResursaDistribuitaDto::getCantitateDistribuita).reversed())
                .toList();
    }

    private static double calculeazaGradMediuOcupare(List<Adapost> listaAdaposturi) {
        int totalCapacitate = 0;
        int totalOcupare = 0;
        for (Adapost a : listaAdaposturi) {
            totalCapacitate += a.getCapacitate();
            totalOcupare += a.getOcupare();
        }
        if (totalCapacitate == 0) {
            return 0.0;
        }
        return Math.round(((double) totalOcupare / totalCapacitate) * 10000.0) / 10000.0;
    }

    private static void scrieLinie(BufferedWriter writer, String c1, String c2, String c3, String c4) throws IOException {
        writer.write(escapeCsv(c1) + "," + escapeCsv(c2) + "," + escapeCsv(c3) + "," + escapeCsv(c4));
        writer.newLine();
    }

    private static String escapeCsv(String valoare) {
        if (valoare == null) {
            return "";
        }
        if (valoare.contains(",") || valoare.contains("\"") || valoare.contains("\n") || valoare.contains("\r")) {
            return "\"" + valoare.replace("\"", "\"\"") + "\"";
        }
        return valoare;
    }
}
