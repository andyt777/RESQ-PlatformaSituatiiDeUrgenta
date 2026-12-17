package ro.upb.resq.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ro.upb.resq.ai.DetectorPromptInjection;
import ro.upb.resq.ai.VectorizatorLocal;
import ro.upb.resq.exception.ResursaInexistentaException;
import ro.upb.resq.model.entity.InstructiuneCetatean;
import ro.upb.resq.model.entity.Misiune;
import ro.upb.resq.model.entity.TraducereVerificata;
import ro.upb.resq.model.entity.ZonaHarta;
import ro.upb.resq.model.enums.CategorieInstructiune;
import ro.upb.resq.model.enums.TipZonaHarta;
import ro.upb.resq.repository.InstructiuneCetateanRepository;
import ro.upb.resq.repository.MisiuneRepository;
import ro.upb.resq.repository.ZonaHartaRepository;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Sfaturile lui Grivei din surse oficiale verificate (IMPLEMENTARE.md — Etapa 4):
 * LLM-ul NU scrie și NU reformulează niciodată aceste texte. Sistemul alege fragmentul potrivit
 * (pe tip de incident, din reguli deterministe de context sau prin căutare „Întreabă-l pe Grivei”)
 * și îl afișează cuvânt cu cuvânt, cu sursa oficială și traduceri verificate de un om (RO/EN/UA/HU).
 */
@Service
public class GriveiSfaturiService {

    private static final Logger log = LoggerFactory.getLogger(GriveiSfaturiService.class);
    public static final String RASPUNS_NECUNOSCUT_112 =
            "Nu știu sigur — pentru orice pericol imediat sună la 112.";

    private final InstructiuneCetateanRepository instructiuni;
    private final ZonaHartaRepository zoneHarta;
    private final MisiuneRepository misiuni;
    private final VectorizatorLocal vectorizator;
    private final Clock clock;

    public GriveiSfaturiService(InstructiuneCetateanRepository instructiuni,
                                ZonaHartaRepository zoneHarta,
                                MisiuneRepository misiuni,
                                VectorizatorLocal vectorizator,
                                Clock clock) {
        this.instructiuni = instructiuni;
        this.zoneHarta = zoneHarta;
        this.misiuni = misiuni;
        this.vectorizator = vectorizator;
        this.clock = clock;
    }

    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public void populeazaInstructiuniOficialeDacaLipsesc() {
        if (instructiuni.count() > 0) {
            return;
        }
        LocalDateTime acum = LocalDateTime.now(clock);

        // --- CUTREMUR ---
        salveazaCuTraduceri("CUTR-01", "CUTREMUR", CategorieInstructiune.ACTIUNE_IMEDIATA,
                "În timpul cutremurului: protejează capul și rămâi pe loc",
                "Rămâi în interior până se oprește mișcarea. Adăpostește-te sub o masă solidă sau lângă un perete de rezistență, departe de ferestre și mobilier înalt. Nu folosi liftul și nu fugi pe scări în timpul seismului.",
                "DSU / IGSU — Platforma fiipregatit.ro (Ghid Cutremur)", null, 1, acum,
                "During an earthquake: protect your head and stay put",
                "Stay indoors until shaking stops. Take cover under a sturdy table or next to a load-bearing wall, away from windows and tall furniture. Do not use elevators or run down stairs during the tremor.",
                "Під час землетрусу: захистіть голову та залишайтеся на місці",
                "Залишайтеся всередині, поки поштовхи не припиняться. Сховайтеся під міцним столом або біля несучої стіни, подалі від вікон. Не користуйтеся ліфтом і не біжіть сходами під час землетрусу.",
                "Földrengés közben: védje a fejét és maradjon a helyén",
                "Maradjon bent, amíg a rengés meg nem áll. Húzódjon erős asztal alá vagy teherhordó fal mellé, ablakoktól távol. Ne használja a liftet és ne fusson le a lépcsőn rengés közben.");

        salveazaCuTraduceri("CUTR-02", "CUTREMUR", CategorieInstructiune.ACTIUNE_IMEDIATA,
                "După cutremur: verifică gazul și ieși în spațiu deschis",
                "Dacă simți miros de gaz, închide robinetul principal, deschide ferestrele și părăsește clădirea fără a aprinde lumina sau chibrituri. Odată ieșit, mergi într-un spațiu deschis, departe de clădiri și cabluri electrice.",
                "DSU / IGSU — Platforma fiipregatit.ro (După cutremur)", null, 2, acum,
                "After an earthquake: check gas and move to open space",
                "If you smell gas, shut off the main valve, open windows and leave the building without switching lights or lighting matches. Move to an open area away from buildings and power lines.",
                "Після землетрусу: перевірте газ і вийдіть на відкритий простір",
                "Якщо відчуваєте запах газу, перекрийте вентиль, відчиніть вікна та залиште будівлю, не вмикаючи світло і не запалюючи сірники. Відійдіть на відкриту місцевість подалі від будівель.",
                "Földrengés után: ellenőrizze a gázt és menjen nyílt területre",
                "Ha gázszagot érez, zárja el a főcsapot, nyisson ablakot és hagyja el az épületet villanykapcsolás vagy gyufa nélkül. Menjen nyílt területre, távol az épületektől és vezetékektől.");

        // --- INUNDAȚIE ---
        salveazaCuTraduceri("INUND-01", "INUNDATIE", CategorieInstructiune.ACTIUNE_IMEDIATA,
                "Inundație: urcă la etaj superior și oprește curentul",
                "Deconectează energia electrică și gazul doar dacă poți ajunge la panou în siguranță, fără a sta în apă. Mută-te la un etaj superior sau pe un teren înalt și nu traversa cursuri de apă cu curent rapid.",
                "DSU / IGSU — Platforma fiipregatit.ro (Ghid Inundații)", "APA_INUNDATIE", 1, acum,
                "Flood: move to higher ground and shut off power safely",
                "Disconnect electricity and gas only if you can reach the panel safely without standing in water. Move to an upper floor or high ground and never walk or drive through moving floodwater.",
                "Повінь: підніміться вище та безпечно вимкніть електрику",
                "Вимкніть електрику та газ лише якщо можете безпечно дістатися щитка, не стоячи у воді. Підніміться на верхній поверх або височину і не переходьте швидку воду.",
                "Árvíz: menjen magasabb szintre és biztonságosan áramtalanítson",
                "Csak akkor kapcsolja le az áramot és a gázt, ha szárazon eléri a kapcsolót. Menjen emeletre vagy magasabb területre, és ne keljen át gyors folyású vízen.");

        // --- CONTEXT: FUM / INCENDIU ---
        salveazaCuTraduceri("CTX-FUM", "INCENDIU", CategorieInstructiune.CONTEXT,
                "Fum dens: deplasează-te aplecat și acoperă gura cu un material umed",
                "Aerul respirabil rămâne aproape de podea. Acoperă nasul și gura cu o cârpă umedă, deplasează-te cât mai jos spre ieșire și verifică temperatura ușilor cu dosul palmei înainte de a le deschide.",
                "DSU / IGSU — Ghid Incendiu în locuință", "FUM", 1, acum,
                "Dense smoke: stay low and cover mouth with a damp cloth",
                "Breathable air stays close to the floor. Cover your nose and mouth with a damp cloth, crawl low toward the exit and test doors with the back of your hand before opening.",
                "Густий дим: рухайтеся низько і прикрийте рот вологою тканиною",
                "Придатне для дихання повітря залишається біля підлоги. Прикрийте ніс і рот вологою тканиною, рухайтеся низько до виходу та перевіряйте двері тильною стороною долоні.",
                "Sűrű füst: maradjon alacsonyan és takarja el a száját nedves ruhával",
                "A belélegezhető levegő a padló közelében marad. Takarja el az orrát és a száját nedves ruhával, haladjon alacsonyan a kijárat felé, és kézháttal ellenőrizze az ajtók hőmérsékletét.");

        // --- CONTEXT: ZONĂ EXCLUDERE / ACCIDENT CHIMIC ---
        salveazaCuTraduceri("CTX-EXCLUDERE", "ACCIDENT_CHIMIC", CategorieInstructiune.CONTEXT,
                "Zonă de excludere: rămâi în casă și etanșează ferestrele",
                "Rămâi în interior, închide toate ușile și ferestrele, oprește ventilația și aerul condiționat. Așază prosoape umede la crăpăturile ușilor și așteaptă semnalul oficial al autorităților înainte de a ieși.",
                "DSU / IGSU — Adăpostire pe loc (Accident chimic)", "ZONA_EXCLUDERE", 1, acum,
                "Exclusion zone: shelter in place and seal windows",
                "Stay indoors, close all doors and windows, and turn off ventilation and air conditioning. Place wet towels at door gaps and wait for official clearance before going outside.",
                "Зона відчуження: залишайтеся вдома та герметизуйте вікна",
                "Залишайтеся в приміщенні, зачиніть усі двері та вікна, вимкніть вентиляцію та кондиціонер. Покладіть вологі рушники біля щілин і чекайте офіційного дозволу.",
                "Kizárási zóna: maradjon bent és tömítse az ablakokat",
                "Maradjon zárt térben, csukja be az összes ajtót és ablakot, kapcsolja ki a szellőztetést. Tegyen nedves törölközőket a résekhez és várja meg a hatósági jelzést.");

        // --- CONTEXT: NOAPTE + PANĂ DE CURENT ---
        salveazaCuTraduceri("CTX-NOAPTE-CURENT", "GENERAL", CategorieInstructiune.CONTEXT,
                "Pană de curent pe timp de noapte: folosește lanterna, nu lumânări",
                "Folosește o lanternă cu baterii sau lumina telefonului în mod economic. Evită lumânările și flacăra deschisă din cauza riscului de incendiu și de posibile scurgeri de gaze. Păstrează bateria telefonului pentru urgențe.",
                "DSU — Recomandări pană de curent", "NOAPTE_CURENT", 2, acum,
                "Nighttime power outage: use a flashlight, not candles",
                "Use a battery flashlight or phone light in power-saving mode. Avoid candles and open flames due to fire and gas-leak risks. Conserve phone battery for emergency calls.",
                "Відключення світла вночі: використовуйте ліхтарик, а не свічки",
                "Використовуйте ліхтарик на батарейках. Уникайте свічок та відкритого вогню через ризик пожежі та витоку газу. Бережіть заряд телефону для екстрених викликів.",
                "Éjszakai áramszünet: használjon zseblámpát, ne gyertyát",
                "Használjon elemes zseblámpát. Kerülje a gyertyákat és a nyílt lángot a tűz- és gázszivárgás-veszély miatt. Kímélje a telefon akkumulátorát.");

        // --- SIGURANȚĂ VOLUNTAR ---
        salveazaCuTraduceri("VOL-INUND", "INUNDATIE", CategorieInstructiune.SIGURANTA_VOLUNTAR,
                "Siguranță voluntar — Zonă inundată",
                "Zonă inundată: nu intra pe jos în apă mai sus de genunchi — poate ascunde curenți puternici, capace de canal lipsă sau cabluri electrice sub tensiune. Folosește vesta de salvare și comunică dispeceratului orice drum blocat.",
                "IGSU — Norme siguranță voluntari intervenție inundații", "ZONA_INUNDATA", 1, acum,
                "Volunteer safety — Flooded area",
                "Flooded zone: never walk into water above knee depth — hidden currents, open manholes or live wires may be present. Wear a life vest and report blocked roads to dispatch.",
                null, null, null, null);

        salveazaCuTraduceri("VOL-CUTR", "CUTREMUR", CategorieInstructiune.SIGURANTA_VOLUNTAR,
                "Siguranță voluntar — După cutremur",
                "Nu intra singur în clădiri avariate sau cu fisuri vizibile. Predă resursele la intrare sau în spațiu deschis și semnalează imediat coordonatorului orice risc de prăbușire sau miros de gaz.",
                "IGSU — Norme siguranță echipe voluntare post-cutremur", null, 2, acum,
                "Volunteer safety — Post-earthquake",
                "Do not enter damaged buildings alone. Hand over supplies at the entrance or in open areas and report structural hazards or gas smells immediately.",
                null, null, null, null);

        salveazaCuTraduceri("VOL-GEN", "GENERAL", CategorieInstructiune.SIGURANTA_VOLUNTAR,
                "Siguranță voluntar — Reguli generale pe teren",
                "Păstrează telefonul încărcat, confirmă pornirea și livrarea cu codul de 6 cifre de la beneficiar și lasă o notiță în misiune dacă accesul este îngreunat.",
                "ResQ / Crucea Roșie — Protocol teren voluntari", null, 3, acum,
                "Volunteer safety — General field rules",
                "Keep your phone charged, confirm delivery with the 6-digit recipient code, and add a mission note if access is restricted.",
                null, null, null, null);

        // --- RUCSACUL LUI GRIVEI ---
        salveazaCuTraduceri("RUC-01", "GENERAL", CategorieInstructiune.RUCSAC,
                "Apă potabilă pentru 3 zile",
                "Minimum 2–3 litri de apă potabilă pe zi de persoană (pentru 3 zile), în sticle sigilate.",
                "DSU — Kitul de supraviețuire (fiipregatit.ro)", null, 1, acum,
                "Drinking water for 3 days", "At least 2–3 liters of sealed drinking water per person per day for 3 days.",
                "Питна вода на 3 дні", "Щонайменше 2–3 літри питної води на особу на день протягом 3 днів.",
                "Ivóvíz 3 napra", "Legalább napi 2–3 liter bontatlan ivóvíz személyenként 3 napra.");

        salveazaCuTraduceri("RUC-02", "GENERAL", CategorieInstructiune.RUCSAC,
                "Alimente neperisabile pentru 3 zile",
                "Conserve cu cheiță, biscuiți, fructe uscate, batoane energizante și hrană specifică pentru sugari sau regimuri medicale.",
                "DSU — Kitul de supraviețuire (fiipregatit.ro)", null, 2, acum,
                "Non-perishable food for 3 days", "Easy-open canned food, biscuits, dried fruit, energy bars and baby/medical food.",
                "Продукти тривалого зберігання на 3 дні", "Консерви, печиво, сухофрукти, енергетичні батончики та дитяче харчування.",
                "Tartós élelmiszer 3 napra", "Konzervek, kekszek, aszalt gyümölcsök, energiaszeletek és bébiétel.");

        salveazaCuTraduceri("RUC-03", "GENERAL", CategorieInstructiune.RUCSAC,
                "Lanternă, baterii de rezervă și baterie externă",
                "Lanternă LED, baterii de rezervă, powerbank încărcat pentru telefon și un radio portabil cu baterii.",
                "DSU — Kitul de supraviețuire (fiipregatit.ro)", null, 3, acum,
                "Flashlight, spare batteries and power bank", "LED flashlight, spare batteries, charged power bank and portable battery radio.",
                "Ліхтарик, батарейки та павербанк", "Світлодіодний ліхтарик, запасні батарейки, заряджений павербанк і портативне радіо.",
                "Zseblámpa, tartalék elemek és powerbank", "LED zseblámpa, tartalék elemek, feltöltött powerbank és hordozható rádió.");

        salveazaCuTraduceri("RUC-04", "GENERAL", CategorieInstructiune.RUCSAC,
                "Medicamente esențiale și trusă de prim ajutor",
                "Rezervă de 3–5 zile din medicamentele cronice (cu rețetă/listă), plasturi, comprese sterile, dezinfectant și analgezice.",
                "DSU — Kitul de supraviețuire (fiipregatit.ro)", null, 4, acum,
                "Essential medicines and first aid kit", "3–5 days of chronic medications, bandages, sterile gauze, antiseptic and pain relievers.",
                "Необхідні ліки та аптечка", "Запас хронічних ліків на 3–5 днів, пластирі, стерильні серветки та антисептик.",
                "Alapvető gyógyszerek és elsősegélycsomag", "3–5 napra elegendő rendszeres gyógyszer, kötszerek, fertőtlenítő és fájdalomcsillapító.");

        salveazaCuTraduceri("RUC-05", "GENERAL", CategorieInstructiune.RUCSAC,
                "Documente importante în folie impermeabilă + numerar",
                "Copii după actele de identitate, acte medicale, polițe, numere de telefon scrise pe hârtie și o sumă mică de numerar.",
                "DSU — Kitul de supraviețuire (fiipregatit.ro)", null, 5, acum,
                "Important documents in waterproof pouch + cash", "Copies of IDs, medical records, emergency phone numbers on paper and small cash.",
                "Важливі документи у водонепроникному пакеті + готівка", "Копії документів, медичні довідки, номери телефонів на папері та невелика сума готівки.",
                "Fontos iratok vízálló tasakban + készpénz", "Személyi iratok másolatai, orvosi papírok, telefonszámok papíron és némi készpénz.");

        log.info("Instrucțiuni oficiale Grivei inițializate: {} cartonașe.", instructiuni.count());
    }

    @Transactional(readOnly = true)
    public List<CartonasSfatDto> sfaturiPentruIncident(String tipIncident, String limba) {
        List<String> tipuri = (tipIncident == null || tipIncident.isBlank())
                ? List.of("GENERAL", "CUTREMUR", "INUNDATIE", "INCENDIU", "ACCIDENT_CHIMIC")
                : List.of(tipIncident.trim().toUpperCase(Locale.ROOT), "GENERAL");
        return instructiuni.findByActivTrueAndTipIncidentInOrderByOrdineAsc(tipuri).stream()
                .filter(i -> i.getCategorie() == CategorieInstructiune.ACTIUNE_IMEDIATA
                        || i.getCategorie() == CategorieInstructiune.CONTEXT)
                .map(i -> toDto(i, limba, null))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<CartonasSfatDto> listaRucsac(String limba) {
        return instructiuni.findByActivTrueAndCategorieOrderByOrdineAsc(CategorieInstructiune.RUCSAC).stream()
                .map(i -> toDto(i, limba, null))
                .toList();
    }

    /**
     * Reguli deterministe de context (fără AI): fum, GPS în zonă de excludere / inundată,
     * noapte + pană de curent, apă/inundație.
     */
    @Transactional(readOnly = true)
    public List<CartonasSfatDto> sfaturiContextuale(String descriere, Double lat, Double lon,
                                                    Boolean esteNoapte, String limba) {
        Map<String, String> declansate = new LinkedHashMap<>();
        String norm = DetectorPromptInjection.faraDiacritice(descriere);

        if (norm.contains("fum") || norm.contains("incend") || norm.contains("smoke") || norm.contains("fust")) {
            declansate.put("FUM", "Detectat cuvântul „fum / incendiu” în descriere");
        }
        if (norm.contains("inund") || norm.contains("apa crest") || norm.contains("flood") || norm.contains("arviz")) {
            declansate.put("APA_INUNDATIE", "Detectat context de inundație în descriere");
        }
        boolean noapte = Boolean.TRUE.equals(esteNoapte) || LocalDateTime.now(clock).getHour() >= 20
                || LocalDateTime.now(clock).getHour() < 6;
        if (noapte && (norm.contains("curent") || norm.contains("fara lumina") || norm.contains("bezna")
                || norm.contains("power") || norm.contains("aram"))) {
            declansate.put("NOAPTE_CURENT", "Noapte + pană de curent semnalată");
        }
        if (lat != null && lon != null) {
            List<ZonaHarta> zone = zoneHarta.findAll();
            for (ZonaHarta z : zone) {
                if (z.getTip() == TipZonaHarta.EXCLUDERE && inPoligonSigur(lat, lon, z.getGeometrieGeojson())) {
                    declansate.put("ZONA_EXCLUDERE", "Locația se află într-o zonă de excludere activă (" + z.getNume() + ")");
                }
                if (z.getTip() == TipZonaHarta.INUNDATA && inPoligonSigur(lat, lon, z.getGeometrieGeojson())) {
                    declansate.put("APA_INUNDATIE", "Locația se află într-o zonă inundată activă (" + z.getNume() + ")");
                }
            }
        }
        if (declansate.isEmpty()) {
            return List.of();
        }
        List<InstructiuneCetatean> toate = instructiuni.findByActivTrueOrderByTipIncidentAscOrdineAsc();
        List<CartonasSfatDto> rezultat = new ArrayList<>();
        for (Map.Entry<String, String> entry : declansate.entrySet()) {
            toate.stream()
                    .filter(i -> entry.getKey().equals(i.getRegulaContext()))
                    .findFirst()
                    .ifPresent(i -> rezultat.add(toDto(i, limba, entry.getValue())));
        }
        return rezultat;
    }

    /** „Întreabă-l pe Grivei” (cetățean): alege cartonașul oficial cuvânt cu cuvânt sau trimite la 112. */
    @Transactional(readOnly = true)
    public RaspunsIntrebareGrivei intreaba(String intrebare, String limba) {
        if (intrebare == null || intrebare.isBlank()) {
            return new RaspunsIntrebareGrivei(false, RASPUNS_NECUNOSCUT_112, null);
        }
        double[] vecQ = vectorizator.vectorizeaza(intrebare);
        List<InstructiuneCetatean> candidate = instructiuni.findByActivTrueOrderByTipIncidentAscOrdineAsc().stream()
                .filter(i -> i.getCategorie() != CategorieInstructiune.SIGURANTA_VOLUNTAR)
                .toList();

        InstructiuneCetatean ceaMaiBuna = null;
        double scorMax = 0.0;
        for (InstructiuneCetatean inst : candidate) {
            String textCautare = inst.getTipIncident() + " " + inst.getTitluRo() + " " + inst.getContinutRo();
            String vecJson = vectorizator.serializeazaVector(vectorizator.vectorizeaza(textCautare));
            String tokeni = vectorizator.serializeazaTokeni(textCautare);
            double scor = vectorizator.scorHibrid(intrebare, vecQ, vecJson, tokeni);
            if (scor > scorMax) {
                scorMax = scor;
                ceaMaiBuna = inst;
            }
        }
        if (ceaMaiBuna == null || scorMax < 0.24) {
            return new RaspunsIntrebareGrivei(false, RASPUNS_NECUNOSCUT_112, null);
        }
        CartonasSfatDto cartonas = toDto(ceaMaiBuna, limba, "Selectat exact din ghidul oficial (fără reformulare AI)");
        return new RaspunsIntrebareGrivei(true, cartonas.continut(), cartonas);
    }

    /** Sfaturi de siguranță pentru voluntar înainte de pornirea misiunii. */
    @Transactional(readOnly = true)
    public List<CartonasSfatDto> sfaturiPentruVoluntar(Long misiuneId, String limba) {
        Misiune misiune = misiuni.findById(misiuneId)
                .orElseThrow(() -> new ResursaInexistentaException("Misiune", misiuneId));
        List<String> tipuri = new ArrayList<>();
        if (misiune.getCerere().getIncident() != null) {
            tipuri.add(misiune.getCerere().getIncident().getTip().name());
        }
        // Verificăm și dacă cererea e într-o zonă inundată
        double lat = misiune.getCerere().getLatitudine();
        double lon = misiune.getCerere().getLongitudine();
        boolean inZonaInundata = zoneHarta.findAll().stream()
                .anyMatch(z -> z.getTip() == TipZonaHarta.INUNDATA
                        && inPoligonSigur(lat, lon, z.getGeometrieGeojson()));
        if (inZonaInundata && !tipuri.contains("INUNDATIE")) {
            tipuri.add("INUNDATIE");
        }
        tipuri.add("GENERAL");

        return instructiuni.findByActivTrueAndTipIncidentInOrderByOrdineAsc(tipuri).stream()
                .filter(i -> i.getCategorie() == CategorieInstructiune.SIGURANTA_VOLUNTAR)
                .sorted(Comparator.comparingInt(i -> "GENERAL".equals(i.getTipIncident()) ? 1 : 0))
                .map(i -> toDto(i, limba, inZonaInundata && "INUNDATIE".equals(i.getTipIncident())
                        ? "Locația misiunii este într-o zonă inundată activă" : null))
                .toList();
    }

    private void salveazaCuTraduceri(String cod, String tipIncident, CategorieInstructiune categorie,
                                     String titluRo, String continutRo, String sursa, String regulaContext,
                                     int ordine, LocalDateTime acum,
                                     String titluEn, String continutEn,
                                     String titluUa, String continutUa,
                                     String titluHu, String continutHu) {
        InstructiuneCetatean inst = new InstructiuneCetatean(
                cod, tipIncident, categorie, titluRo, continutRo, sursa, regulaContext, ordine);
        if (titluEn != null && continutEn != null) {
            inst.adaugaTraducere("EN", titluEn, continutEn, "Echipa ResQ / DSU", acum);
        }
        if (titluUa != null && continutUa != null) {
            inst.adaugaTraducere("UA", titluUa, continutUa, "Voluntar traducător verificat", acum);
        }
        if (titluHu != null && continutHu != null) {
            inst.adaugaTraducere("HU", titluHu, continutHu, "Voluntar traducător verificat", acum);
        }
        instructiuni.save(inst);
    }

    private static CartonasSfatDto toDto(InstructiuneCetatean inst, String limbaCeruta, String motivContext) {
        String limbaNorm = (limbaCeruta == null || limbaCeruta.isBlank()) ? "RO" : limbaCeruta.trim().toUpperCase(Locale.ROOT);
        Optional<TraducereVerificata> trad = inst.traducerePentru(limbaNorm);
        if (trad.isPresent()) {
            TraducereVerificata t = trad.get();
            return new CartonasSfatDto(
                    inst.getCod(), inst.getTipIncident(), inst.getCategorie().name(),
                    t.getTitlu(), t.getContinut(), inst.getSursaOficiala(),
                    t.getLimba(), true, t.getVerificataDe(), motivContext);
        }
        // Fără traducere verificată de un om → afișăm întotdeauna originalul oficial în română.
        return new CartonasSfatDto(
                inst.getCod(), inst.getTipIncident(), inst.getCategorie().name(),
                inst.getTitluRo(), inst.getContinutRo(), inst.getSursaOficiala(),
                "RO", true, "Sursă oficială RO", motivContext);
    }

    private static boolean inPoligonSigur(double lat, double lon, String geojson) {
        try {
            return GeometrieUtil.punctInPoligon(lat, lon, geojson);
        } catch (RuntimeException ignorat) {
            return false;
        }
    }

    public record CartonasSfatDto(
            String cod,
            String tipIncident,
            String categorie,
            String titlu,
            String continut,
            String sursaOficiala,
            String limbaAfisata,
            boolean verificatDeOm,
            String verificatDe,
            String motivContext
    ) {
    }

    public record RaspunsIntrebareGrivei(
            boolean gasit,
            String mesaj,
            CartonasSfatDto cartonas
    ) {
    }
}
