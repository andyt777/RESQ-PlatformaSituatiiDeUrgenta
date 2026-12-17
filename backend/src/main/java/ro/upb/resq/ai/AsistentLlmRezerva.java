package ro.upb.resq.ai;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Implementarea locală (rezervă deterministă) a {@link AsistentLlm}: funcționează integral
 * fără cheie API, fără costuri și fără dependențe externe. Respectă aceleași ieșiri structurate
 * și aceleași reguli stricte (nu ia decizii, nu inventează surse).
 */
@Component("asistentLlmRezerva")
public class AsistentLlmRezerva implements AsistentLlm {

    private static final Pattern NR_PERSOANE = Pattern.compile(
            "(?i)\\b(?:suntem|sunt|avem|famil[a-z]+\\s+de|we\\s+are|there\\s+are|нас|vagyunk)\\s+(\\d{1,2})\\b"
                    + "|\\b(\\d{1,2})\\s*(?:persoane|oameni|adulti|copii|batrani|people|persons|людей|fő|személy)\\b");
    private static final Pattern CHIRILIC = Pattern.compile("[\\u0400-\\u04FF]");
    private static final Pattern MAGHIARA = Pattern.compile("(?i)\\b(seg[ií]ts[eé]g|v[ií]z|s[eé]r[uü]lt|gyerek|id[oő]s|ember|[aá]rv[ií]z|t[uű]z|gy[oó]gyszer|vagyunk|nincs)\\b");
    private static final Pattern ENGLEZA = Pattern.compile("(?i)\\b(help|water|food|injured|hurt|elderly|children|flood|fire|earthquake|medicine|people|trapped|need|please)\\b");

    private static final Map<String, String> GLOSAR_URGENTA = new LinkedHashMap<>();

    static {
        // Engleză
        GLOSAR_URGENTA.put("need help", "avem nevoie de ajutor");
        GLOSAR_URGENTA.put("no water", "nu avem apă");
        GLOSAR_URGENTA.put("need water", "avem nevoie de apă");
        GLOSAR_URGENTA.put("drinking water", "apă potabilă");
        GLOSAR_URGENTA.put("water", "apă");
        GLOSAR_URGENTA.put("food", "alimente");
        GLOSAR_URGENTA.put("medicine", "medicamente");
        GLOSAR_URGENTA.put("injured", "rănit/răniți");
        GLOSAR_URGENTA.put("elderly", "vârstnici");
        GLOSAR_URGENTA.put("children", "copii");
        GLOSAR_URGENTA.put("flood", "inundație");
        GLOSAR_URGENTA.put("fire", "incendiu");
        GLOSAR_URGENTA.put("earthquake", "cutremur");
        GLOSAR_URGENTA.put("trapped", "blocați");
        GLOSAR_URGENTA.put("people", "persoane");
        // Ucraineană
        GLOSAR_URGENTA.put("допоможіть", "ajutor");
        GLOSAR_URGENTA.put("допомога", "ajutor");
        GLOSAR_URGENTA.put("вода", "apă");
        GLOSAR_URGENTA.put("води", "apă");
        GLOSAR_URGENTA.put("їжа", "alimente");
        GLOSAR_URGENTA.put("ліки", "medicamente");
        GLOSAR_URGENTA.put("поранений", "rănit");
        GLOSAR_URGENTA.put("поранені", "răniți");
        GLOSAR_URGENTA.put("діти", "copii");
        GLOSAR_URGENTA.put("людей", "persoane");
        GLOSAR_URGENTA.put("повінь", "inundație");
        // Maghiară
        GLOSAR_URGENTA.put("segítség", "ajutor");
        GLOSAR_URGENTA.put("víz", "apă");
        GLOSAR_URGENTA.put("étel", "alimente");
        GLOSAR_URGENTA.put("gyógyszer", "medicamente");
        GLOSAR_URGENTA.put("sérült", "rănit");
        GLOSAR_URGENTA.put("gyerek", "copil/copii");
        GLOSAR_URGENTA.put("idős", "vârstnic");
        GLOSAR_URGENTA.put("árvíz", "inundație");
        GLOSAR_URGENTA.put("tűz", "incendiu");
    }

    private final DetectorPromptInjection detector;

    public AsistentLlmRezerva(DetectorPromptInjection detector) {
        this.detector = detector;
    }

    @Override
    public String numeFurnizor() {
        return "REZERVA";
    }

    @Override
    public String numeModel() {
        return "determinist-local-v1";
    }

    @Override
    public boolean esteExtern() {
        return false;
    }

    @Override
    public RezultatExtragereCerere extrageDinText(String textAnonimizat, List<String> resurseDisponibile) {
        boolean ostil = detector.esteTextOstil(textAnonimizat);
        String sursa = ostil ? detector.curataPentruDate(textAnonimizat) : (textAnonimizat == null ? "" : textAnonimizat);
        String norm = DetectorPromptInjection.faraDiacritice(sursa);
        String limba = detecteazaLimba(sursa);

        Integer nrPersoane = extrageNumarPersoane(sursa);
        boolean areRaniti = contineOricare(norm, "ranit", "sangerez", "sange", "inconstient", "fractur",
                "arsur", "injured", "bleeding", "wounded", "serult", "поранен");
        boolean areVulnerabili = contineOricare(norm, "bunic", "batran", "varstnic", "copil", "copii",
                "bebelus", "gravida", "dizabil", "imobilizat", "elderly", "child", "baby", "idos", "gyerek", "діт");

        List<ResursaExtrasa> resurse = extrageResurse(norm, sursa, nrPersoane == null ? 1 : nrPersoane, resurseDisponibile);

        String nivelSugerat = null;
        if (!ostil) {
            if (areRaniti || contineOricare(norm, "inconstient", "blocat", "acoperis", "apa creste", "incendiu", "trapped")) {
                nivelSugerat = "CRITIC";
            } else if (areVulnerabili || contineOricare(norm, "fara apa", "nu mai avem apa", "medicamente", "evacuar", "inundat")) {
                nivelSugerat = "RIDICAT";
            } else if (!resurse.isEmpty()) {
                nivelSugerat = "MEDIU";
            } else {
                nivelSugerat = "SCAZUT";
            }
        }

        String nota = ostil
                ? "Am extras doar datele utile; instrucțiunile din text au fost ignorate. Verifică și confirmă câmpurile."
                : "Grivei a completat propunerea din mesajul tău (mod local, fără cheie API). Verifică și confirmă înainte de trimitere.";

        return new RezultatExtragereCerere(
                nrPersoane,
                areRaniti,
                areVulnerabili,
                nivelSugerat,
                resurse,
                limba,
                ostil,
                numeFurnizor(),
                nota
        );
    }

    @Override
    public RezultatTraducere traduceInRomana(String textAnonimizat) {
        if (textAnonimizat == null || textAnonimizat.isBlank()) {
            return new RezultatTraducere("RO", "", false, numeFurnizor());
        }
        String limba = detecteazaLimba(textAnonimizat);
        if ("RO".equals(limba)) {
            return new RezultatTraducere("RO", textAnonimizat, false, numeFurnizor());
        }

        String lower = textAnonimizat.toLowerCase(Locale.ROOT);
        List<String> termeniTradusi = new ArrayList<>();
        for (Map.Entry<String, String> entry : GLOSAR_URGENTA.entrySet()) {
            if (lower.contains(entry.getKey())) {
                String ro = entry.getValue();
                if (!termeniTradusi.contains(ro)) {
                    termeniTradusi.add(ro);
                }
            }
        }
        String traducere = termeniTradusi.isEmpty()
                ? "[Traducere automată offline indisponibilă pentru " + limba + " — verifică textul original]"
                : "[Termeni cheie " + limba + " → RO]: " + String.join(", ", termeniTradusi);
        return new RezultatTraducere(limba, traducere, true, numeFurnizor());
    }

    @Override
    public String genereazaRezumatText(String tipRezumat, String contextFapteJson) {
        return "Rezumat operațional (" + tipRezumat + ", generat determinist fără cheie API externă): "
                + (contextFapteJson == null ? "fără date suplimentare." : contextFapteJson);
    }

    @Override
    public String raspundeCopilot(String intrebareUtilizator, String contextFapteSiFragmenteJson) {
        if (contextFapteSiFragmenteJson == null || contextFapteSiFragmenteJson.isBlank()) {
            return "Nu știu — nu am găsit nicio sursă oficială sau date operaționale care să răspundă la această întrebare.";
        }
        return contextFapteSiFragmenteJson;
    }

    public static String detecteazaLimba(String text) {
        if (text == null || text.isBlank()) {
            return "RO";
        }
        if (CHIRILIC.matcher(text).find()) {
            return "UA";
        }
        if (MAGHIARA.matcher(text).find()) {
            return "HU";
        }
        String norm = DetectorPromptInjection.faraDiacritice(text);
        boolean areCuvinteRo = contineOricare(norm, "suntem", "avem", "nevoie", "ajutor", "apa", "ranit", "bunic", "copii", "strada");
        if (!areCuvinteRo && ENGLEZA.matcher(text).find()) {
            return "EN";
        }
        return "RO";
    }

    private static Integer extrageNumarPersoane(String text) {
        Matcher m = NR_PERSOANE.matcher(text);
        if (m.find()) {
            String grup = m.group(1) != null ? m.group(1) : m.group(2);
            if (grup != null) {
                int val = Integer.parseInt(grup);
                return Math.max(1, Math.min(val, 50));
            }
        }
        return null;
    }

    private static List<ResursaExtrasa> extrageResurse(String norm, String original, int nrPers,
                                                       List<String> resurseDisponibile) {
        List<ResursaExtrasa> lista = new ArrayList<>();
        String lowerOrig = original.toLowerCase(Locale.ROOT);
        int bazaApa = Math.max(2, nrPers * 3);
        int bazaPachete = Math.max(1, nrPers);

        if (contineOricare(norm, "apa", "sete", "water", "viz") || lowerOrig.contains("вод")) {
            adaugaDacaGasita(lista, resurseDisponibile, "apa", bazaApa);
        }
        if (contineOricare(norm, "aliment", "mancare", "hrana", "conserve", "paine", "food", "etel")
                || lowerOrig.contains("їж")) {
            adaugaDacaGasita(lista, resurseDisponibile, "conserv", bazaPachete);
        }
        if (contineOricare(norm, "medicament", "insulina", "pansament", "trusa", "ranit", "medicine", "gyogyszer")
                || lowerOrig.contains("лік")) {
            adaugaDacaGasita(lista, resurseDisponibile, "trusa", 1);
            if (contineOricare(norm, "medicament", "analgezic", "febra", "pastil", "insulina")) {
                adaugaDacaGasita(lista, resurseDisponibile, "analgez", 1);
            }
        }
        if (contineOricare(norm, "igiena", "sapun", "scutece", "bebelus", "hygiene")) {
            adaugaDacaGasita(lista, resurseDisponibile, "igien", bazaPachete);
        }
        if (contineOricare(norm, "patura", "paturi", "frig", "blanket")) {
            adaugaDacaGasita(lista, resurseDisponibile, "patur", bazaPachete);
        }
        return lista;
    }

    private static void adaugaDacaGasita(List<ResursaExtrasa> tinta, List<String> disponibile,
                                         String prefixNorm, int cantitate) {
        if (disponibile == null || disponibile.isEmpty()) {
            return;
        }
        for (String nume : disponibile) {
            String n = DetectorPromptInjection.faraDiacritice(nume);
            if (n.contains(prefixNorm)) {
                boolean exista = tinta.stream().anyMatch(r -> r.numeResursa().equalsIgnoreCase(nume));
                if (!exista) {
                    tinta.add(new ResursaExtrasa(nume, Math.max(1, Math.min(cantitate, 100))));
                }
                return;
            }
        }
    }

    private static boolean contineOricare(String text, String... cuvinte) {
        for (String c : cuvinte) {
            if (text.contains(c)) {
                return true;
            }
        }
        return false;
    }
}
