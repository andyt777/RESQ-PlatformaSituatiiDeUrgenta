package ro.upb.resq.service;

import jakarta.validation.ValidationException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ro.upb.resq.exception.ResursaInexistentaException;
import ro.upb.resq.model.dto.OcupareAdapostDto;
import ro.upb.resq.model.dto.RaportDto;
import ro.upb.resq.model.dto.ResursaDistribuitaDto;
import ro.upb.resq.model.entity.Adapost;
import ro.upb.resq.model.entity.Incident;
import ro.upb.resq.model.entity.Judet;
import ro.upb.resq.model.entity.Raportabil;
import ro.upb.resq.model.entity.Resursa;
import ro.upb.resq.model.enums.NivelUrgenta;
import ro.upb.resq.model.enums.StatusCerere;
import ro.upb.resq.model.enums.TipMiscare;
import ro.upb.resq.repository.AdapostRepository;
import ro.upb.resq.repository.CerereAjutorRepository;
import ro.upb.resq.repository.IncidentRepository;
import ro.upb.resq.repository.JudetRepository;
import ro.upb.resq.repository.MiscareStocRepository;
import ro.upb.resq.repository.ResursaRepository;
import ro.upb.resq.repository.StocRepository;
import ro.upb.resq.repository.raport.CantitatePeResursa;
import ro.upb.resq.repository.raport.IntervalRezolvare;
import ro.upb.resq.repository.raport.NumarPeNivel;
import ro.upb.resq.repository.raport.StocPeJudet;

import java.io.BufferedWriter;
import java.io.IOException;
import java.io.StringWriter;
import java.io.UncheckedIOException;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Generează rapoarte operaționale pe județ și perioadă și exportul CSV manual cu BufferedWriter
 * și DateTimeFormatter, fără biblioteci externe (SPEC 6.9 & 12).
 *
 * Indicatorii se calculează în bază (GROUP BY / proiecții), nu prin încărcarea tuturor entităților
 * din perioadă: un raport pe un an întreg rămâne ieftin.
 *
 * Definiții (SPEC 6.9):
 * - cereri primite: create în perioadă;
 * - cereri rezolvate: cu status REZOLVATA și data rezolvării în perioadă (indiferent când au fost create),
 *   deci pot depăși numărul cererilor primite în aceeași perioadă;
 * - timp mediu de rezolvare: media pe aceleași cereri rezolvate;
 * - resurse distribuite: mișcările IESIRE din perioadă, pe resursă și totalizate pe tip de resursă.
 */
@Service
public class RaportService {

    /** Perioada maximă a unui raport (un an, inclusiv bisect). */
    static final int ZILE_MAXIME = 366;

    private static final DateTimeFormatter FORMAT_DATA = DateTimeFormatter.ofPattern("dd.MM.yyyy");
    private static final DateTimeFormatter FORMAT_DATA_ORA = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm");
    private static final int ZILE_IMPLICITE = 30;
    /** Marcajul de ordine a octeților: Excel recunoaște astfel fișierul ca UTF-8 (diacriticele). */
    private static final char BOM_UTF8 = '﻿';
    /** RFC 4180: rândurile CSV se termină cu CRLF, indiferent de sistemul de operare. */
    private static final String SFARSIT_RAND = "\r\n";
    /** Caracterele cu care o celulă ar fi interpretată ca formulă de Excel/LibreOffice. */
    private static final String INCEPUT_FORMULA = "=+-@\t\r";

    private final CerereAjutorRepository cereri;
    private final MiscareStocRepository miscari;
    private final AdapostRepository adaposturi;
    private final StocRepository stocuri;
    private final JudetRepository judete;
    private final ResursaRepository resurse;
    private final Clock clock;
    private final IncidentRepository incidente;
    private final ScopingJudetService scoping;

    @Autowired
    public RaportService(CerereAjutorRepository cereri, MiscareStocRepository miscari,
                         AdapostRepository adaposturi, StocRepository stocuri,
                         JudetRepository judete, ResursaRepository resurse, Clock clock,
                         IncidentRepository incidente, ScopingJudetService scoping) {
        this.cereri = cereri;
        this.miscari = miscari;
        this.adaposturi = adaposturi;
        this.stocuri = stocuri;
        this.judete = judete;
        this.resurse = resurse;
        this.clock = clock;
        this.incidente = incidente;
        this.scoping = scoping;
    }

    RaportService(CerereAjutorRepository cereri, MiscareStocRepository miscari,
                  AdapostRepository adaposturi, StocRepository stocuri,
                  JudetRepository judete, ResursaRepository resurse, Clock clock) {
        this(cereri, miscari, adaposturi, stocuri, judete, resurse, clock, null, null);
    }

    @Transactional(readOnly = true)
    public RaportDto genereaza(String judetCod, LocalDate de, LocalDate pana) {
        return genereaza(judetCod, de, pana, null);
    }

    @Transactional(readOnly = true)
    public RaportDto genereaza(String judetCod, LocalDate de, LocalDate pana, Long incidentId) {
        LocalDate dataPana = pana == null ? LocalDate.now(clock) : pana;
        LocalDate dataDe = de == null ? dataPana.minusDays(ZILE_IMPLICITE) : de;
        valideazaPerioada(dataDe, dataPana);

        Incident incident = null;
        if (incidentId != null && incidente != null) {
            incident = incidente.findCuDetaliiById(incidentId)
                    .orElseThrow(() -> new ResursaInexistentaException("Incident", incidentId));
            if (scoping != null) {
                scoping.verificaAccesJudet(incident.getJudet().getCod());
            }
        }

        String codNormalizat = null;
        String judetNume = "Toate județele";
        if (judetCod != null && !judetCod.isBlank()) {
            final String codCautat = judetCod.strip().toUpperCase(Locale.ROOT);
            codNormalizat = codCautat;
            Judet judet = judete.findByCod(codCautat)
                    .orElseThrow(() -> new ResursaInexistentaException("Județ", codCautat));
            judetNume = judet.getNume();
        } else if (incident != null) {
            codNormalizat = incident.getJudet().getCod();
            judetNume = incident.getJudet().getNume();
        }

        Set<String> judetePermise = scoping == null ? null : scoping.rezolvaFiltruJudet(codNormalizat);

        LocalDateTime inceput = dataDe.atStartOfDay();
        LocalDateTime sfarsitExclusiv = dataPana.plusDays(1).atStartOfDay();

        RaportDto dto = new RaportDto();
        dto.setJudetCod(codNormalizat == null ? "TOATE" : codNormalizat);
        dto.setJudetNume(judetNume);
        if (incident != null) {
            dto.setIncidentId(incident.getId());
            dto.setIncidentNume(incident.getNume());
        }
        dto.setDe(dataDe);
        dto.setPana(dataPana);

        if (judetePermise != null && judetePermise.isEmpty()) {
            dto.setCereriPeNivel(cereriPeNivel(List.of()));
            dto.setCereriPrimite(0);
            dto.setCereriRezolvate(0);
            dto.setTimpMediuRezolvareMinute(null);
            dto.setResurseDistribuite(List.of());
            dto.setResurseDistribuitePeTip(Map.of());
            dto.setAdaposturi(List.of());
            dto.setGradMediuOcupare(0.0);
            dto.setStocuriPeJudete(Map.of());
            dto.setTotalElementeRaportate(0);
            return dto;
        }

        List<NumarPeNivel> numarate;
        List<IntervalRezolvare> rezolvate;
        if (incidentId != null || judetePermise != null) {
            boolean toateJudetele = judetePermise == null;
            Set<String> listaSql = toateJudetele ? Set.of("__NONE__") : judetePermise;
            numarate = cereri.numarPeNivelPentruRaportCuScoping(
                    toateJudetele, listaSql, incidentId, inceput, sfarsitExclusiv);
            rezolvate = cereri.intervaleRezolvarePentruRaportCuScoping(
                    toateJudetele, listaSql, incidentId, StatusCerere.REZOLVATA, inceput, sfarsitExclusiv);
        } else {
            numarate = cereri.numarPeNivelPentruRaport(codNormalizat, inceput, sfarsitExclusiv);
            rezolvate = cereri.intervaleRezolvarePentruRaport(
                    codNormalizat, StatusCerere.REZOLVATA, inceput, sfarsitExclusiv);
        }

        Map<NivelUrgenta, Long> peNivel = cereriPeNivel(numarate);
        long primite = peNivel.values().stream().mapToLong(Long::longValue).sum();
        dto.setCereriPeNivel(peNivel);
        dto.setCereriPrimite(primite);

        dto.setCereriRezolvate(rezolvate.size());
        dto.setTimpMediuRezolvareMinute(timpMediuMinute(rezolvate));

        List<CantitatePeResursa> iesiri = miscari.totalPeResursaPentruRaport(
                TipMiscare.IESIRE, codNormalizat, inceput, sfarsitExclusiv);
        List<ResursaDistribuitaDto> distribuite = resurseDistribuite(iesiri);
        dto.setResurseDistribuite(distribuite);
        dto.setResurseDistribuitePeTip(totalPeTip(distribuite));

        List<Adapost> listaAdaposturi = (codNormalizat == null
                ? adaposturi.findToateCuJudet()
                : adaposturi.findDinJudet(codNormalizat)).stream()
                .filter(a -> ScopingJudetService.permiteCod(judetePermise, a.getJudet().getCod()))
                .toList();
        dto.setAdaposturi(listaAdaposturi.stream()
                .sorted(Comparator.comparing(Adapost::getNume))
                .map(a -> {
                    OcupareAdapostDto ocupare = OcupareAdapostDto.din(a);
                    ocupare.setEticheta(eticheta(a));
                    return ocupare;
                })
                .toList());
        dto.setGradMediuOcupare(calculeazaGradMediuOcupare(listaAdaposturi));
        List<StocPeJudet> stocuriRaw = stocuri.totalPeJudetPentruRaport(codNormalizat).stream()
                .filter(s -> ScopingJudetService.permiteCod(judetePermise, s.judetCod()))
                .toList();
        dto.setStocuriPeJudete(stocuriPeJudete(stocuriRaw));

        long numarIesiri = iesiri.stream().mapToLong(CantitatePeResursa::miscari).sum();
        dto.setTotalElementeRaportate((int) Math.min(Integer.MAX_VALUE, primite + numarIesiri + listaAdaposturi.size()));
        return dto;
    }

    /** Exportă raportul ca CSV, scris manual cu BufferedWriter și DateTimeFormatter (SPEC 6.9 & 12). */
    @Transactional(readOnly = true)
    public String exportaCsv(String judetCod, LocalDate de, LocalDate pana) {
        return exportaCsv(judetCod, de, pana, null);
    }

    @Transactional(readOnly = true)
    public String exportaCsv(String judetCod, LocalDate de, LocalDate pana, Long incidentId) {
        RaportDto raport = genereaza(judetCod, de, pana, incidentId);
        return scrieCsv(raport, LocalDateTime.now(clock));
    }

    /** Perioada corectă și limitată: un interval uriaș ar încărca inutil baza (răspuns 400). */
    static void valideazaPerioada(LocalDate de, LocalDate pana) {
        if (de.isAfter(pana)) {
            throw new ValidationException("Data de început nu poate fi după data de sfârșit.");
        }
        if (ChronoUnit.DAYS.between(de, pana) > ZILE_MAXIME) {
            throw new ValidationException("Perioada raportului poate avea cel mult " + ZILE_MAXIME + " de zile.");
        }
    }

    /**
     * Metodă separată (testabilă direct) pentru generarea conținutului CSV cu BufferedWriter.
     * Începe cu BOM UTF-8 și folosește CRLF; celulele sunt protejate împotriva injecției de formule.
     */
    static String scrieCsv(RaportDto raport, LocalDateTime generatLa) {
        StringWriter sw = new StringWriter();
        try (BufferedWriter writer = new BufferedWriter(sw)) {
            writer.write(BOM_UTF8);
            writer.write("Sectiune,Indicator,Valoare,Detalii");
            writer.write(SFARSIT_RAND);

            scrieLinie(writer, "Sumar", "Judet", raport.getJudetNume() + " (" + raport.getJudetCod() + ")", "");
            if (raport.getIncidentNume() != null) {
                scrieLinie(writer, "Sumar", "Incident", raport.getIncidentNume(),
                        raport.getIncidentId() == null ? "" : "#" + raport.getIncidentId());
            }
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

            for (Map.Entry<String, Long> tip : raport.getResurseDistribuitePeTip().entrySet()) {
                scrieLinie(writer, "Resurse distribuite pe tip", tip.getKey(),
                        String.valueOf(tip.getValue()), "unitati cumulate");
            }

            for (ResursaDistribuitaDto r : raport.getResurseDistribuite()) {
                scrieLinie(writer, "Resurse distribuite", r.getResursaNume(),
                        String.valueOf(r.getCantitateDistribuita()), r.getUnitateMasura() + " (" + r.getTipResursa() + ")");
            }

            for (OcupareAdapostDto a : raport.getAdaposturi()) {
                String eticheta = a.getEticheta() == null ? a.getNume() : a.getEticheta();
                scrieLinie(writer, "Adaposturi", eticheta,
                        String.format(Locale.ROOT, "%.1f%%", a.getGradOcupare() * 100.0), a.getJudetCod());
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

    // ---------------------------------------------------------------- calcule

    /** Toate nivelurile apar în raport, cele fără cereri cu 0. */
    private static Map<NivelUrgenta, Long> cereriPeNivel(List<NumarPeNivel> numarate) {
        Map<NivelUrgenta, Long> peNivel = new LinkedHashMap<>();
        for (NivelUrgenta nivel : NivelUrgenta.values()) {
            peNivel.put(nivel, 0L);
        }
        for (NumarPeNivel rand : numarate) {
            peNivel.merge(rand.nivel(), rand.numar(), Long::sum);
        }
        return peNivel;
    }

    /** Media timpului de rezolvare cu java.time.Duration, rotunjită la o zecimală; null fără cereri rezolvate. */
    private static Double timpMediuMinute(List<IntervalRezolvare> rezolvate) {
        if (rezolvate.isEmpty()) {
            return null;
        }
        long totalMinute = 0;
        for (IntervalRezolvare interval : rezolvate) {
            totalMinute += Math.max(0, Duration.between(interval.dataCreare(), interval.dataRezolvare()).toMinutes());
        }
        return Math.round((totalMinute * 10.0) / rezolvate.size()) / 10.0;
    }

    /** Detaliile resurselor (puține rânduri) se citesc o singură dată, după agregarea mișcărilor în bază. */
    private List<ResursaDistribuitaDto> resurseDistribuite(List<CantitatePeResursa> totaluri) {
        if (totaluri.isEmpty()) {
            return List.of();
        }
        Map<Long, Resursa> resurseDupaId = resurse.findAllById(
                        totaluri.stream().map(CantitatePeResursa::resursaId).toList()).stream()
                .collect(Collectors.toMap(Resursa::getId, Function.identity()));
        return totaluri.stream()
                .filter(t -> resurseDupaId.containsKey(t.resursaId()))
                .map(t -> {
                    Resursa r = resurseDupaId.get(t.resursaId());
                    return new ResursaDistribuitaDto(r.getId(), r.getNume(), r.getTip(), r.getUnitateMasura(), t.cantitate());
                })
                .sorted(Comparator.comparing(ResursaDistribuitaDto::getTipResursa)
                        .thenComparing(Comparator.comparingLong(ResursaDistribuitaDto::getCantitateDistribuita).reversed()))
                .toList();
    }

    /** Gruparea pe tip de resursă (SPEC 6.9) cu HashMap, apoi ordonată alfabetic pentru afișare. */
    private static Map<String, Long> totalPeTip(List<ResursaDistribuitaDto> distribuite) {
        Map<String, Long> peTip = new HashMap<>();
        for (ResursaDistribuitaDto r : distribuite) {
            peTip.merge(r.getTipResursa(), r.getCantitateDistribuita(), Long::sum);
        }
        return ordonatDupaCheie(peTip);
    }

    /** HashMap pentru agregarea stocurilor curente pe județe (SPEC 12); filtrul de județ e deja în interogare. */
    private static Map<String, Integer> stocuriPeJudete(List<StocPeJudet> totaluri) {
        Map<String, Integer> stocuriPeJudet = new HashMap<>();
        for (StocPeJudet rand : totaluri) {
            stocuriPeJudet.merge(rand.judetCod(), Math.toIntExact(rand.cantitate()), Integer::sum);
        }
        return ordonatDupaCheie(stocuriPeJudet);
    }

    private static <V> Map<String, V> ordonatDupaCheie(Map<String, V> nesortat) {
        Map<String, V> ordonat = new LinkedHashMap<>();
        nesortat.entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .forEach(e -> ordonat.put(e.getKey(), e.getValue()));
        return ordonat;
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

    // ---------------------------------------------------------------- CSV

    private static void scrieLinie(BufferedWriter writer, String c1, String c2, String c3, String c4) throws IOException {
        writer.write(escapeCsv(c1) + "," + escapeCsv(c2) + "," + escapeCsv(c3) + "," + escapeCsv(c4));
        writer.write(SFARSIT_RAND);
    }

    /**
     * Escape CSV (RFC 4180) plus protecție la injecția de formule (CWE-1236): o valoare care începe cu
     * = + - @ TAB sau CR primește un apostrof în față (afișată ca text) și se pune între ghilimele.
     */
    static String escapeCsv(String valoare) {
        if (valoare == null || valoare.isEmpty()) {
            return "";
        }
        boolean formula = INCEPUT_FORMULA.indexOf(valoare.charAt(0)) >= 0;
        String text = formula ? "'" + valoare : valoare;
        if (formula || text.contains(",") || text.contains(";") || text.contains("\"")
                || text.contains("\n") || text.contains("\r")) {
            return "\"" + text.replace("\"", "\"\"") + "\"";
        }
        return text;
    }

    /**
     * Polimorfism prin interfața Raportabil (SPEC 12): orice entitate din raport (adăpost, cerere,
     * mișcare de stoc) își dă singură eticheta folosită în exportul CSV.
     */
    static String eticheta(Raportabil element) {
        return element.etichetaRaport();
    }
}
