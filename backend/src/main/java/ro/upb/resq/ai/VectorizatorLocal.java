package ro.upb.resq.ai;

import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Vectorizator determinist portabil (128 dimensiuni, feature hashing pe cuvinte și trigrame)
 * + scor hibrid (similaritate cosinus + potrivire lexicală) pentru RAG-ul din ResQ.
 * Funcționează fără API extern, atât pe H2 (prin {@code vector_json}), cât și pe PostgreSQL
 * (cu sincronizare opțională către coloana {@code vector(128)} din pgvector).
 */
@Component
public class VectorizatorLocal {

    public static final int DIMENSIUNE = 128;
    private static final Pattern NON_ALNUM = Pattern.compile("[^a-z0-9]+");
    private static final Set<String> STOPWORDS = Set.of(
            "si", "sau", "dar", "care", "este", "sunt", "pentru", "din", "prin",
            "cum", "cand", "unde", "daca", "unei", "unui", "unor", "fost", "fiind",
            "mai", "mult", "putin", "doar", "cat", "cate", "ce", "cu", "la", "de", "pe",
            "in", "ca", "sa", "se", "nu", "da", "o", "un", "al", "ale", "ai", "au", "am",
            "avem", "are", "conform", "despre", "peste", "sub", "intre", "dupa", "inainte",
            "the", "and", "for", "with", "what", "how", "there", "have", "from"
    );

    public double[] vectorizeaza(String text) {
        double[] vec = new double[DIMENSIUNE];
        if (text == null || text.isBlank()) {
            return vec;
        }
        Set<String> tokeni = extrageTokeni(text);
        for (String tok : tokeni) {
            adaugaCaracteristica(vec, tok, 1.5);
            String radacina = radacinaSimpla(tok);
            if (!radacina.equals(tok)) {
                adaugaCaracteristica(vec, radacina, 1.2);
            }
            // Trigrame de caractere pentru toleranță la flexiuni românești (bătrâni/bătrânilor, evacuare/evacuării)
            if (tok.length() >= 4) {
                for (int i = 0; i <= tok.length() - 3; i++) {
                    adaugaCaracteristica(vec, "tri:" + tok.substring(i, i + 3), 0.35);
                }
            }
        }
        return normalizeaza(vec);
    }

    public Set<String> extrageTokeni(String text) {
        if (text == null || text.isBlank()) {
            return Set.of();
        }
        String norm = DetectorPromptInjection.faraDiacritice(text);
        String[] parti = NON_ALNUM.split(norm);
        Set<String> rezultat = new LinkedHashSet<>();
        for (String p : parti) {
            if (p.length() >= 2 && !STOPWORDS.contains(p)) {
                rezultat.add(p);
            }
        }
        return rezultat;
    }

    public String serializeazaTokeni(String text) {
        return extrageTokeni(text).stream()
                .map(VectorizatorLocal::radacinaSimpla)
                .distinct()
                .limit(120)
                .collect(Collectors.joining(" "));
    }

    public String serializeazaVector(double[] vec) {
        StringBuilder sb = new StringBuilder(DIMENSIUNE * 8);
        sb.append('[');
        for (int i = 0; i < vec.length; i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append(String.format(Locale.ROOT, "%.5f", vec[i]));
        }
        sb.append(']');
        return sb.toString();
    }

    public double[] deserializeazaVector(String json) {
        double[] vec = new double[DIMENSIUNE];
        if (json == null || json.length() < 3) {
            return vec;
        }
        String curat = json.trim();
        if (curat.startsWith("[")) {
            curat = curat.substring(1);
        }
        if (curat.endsWith("]")) {
            curat = curat.substring(0, curat.length() - 1);
        }
        String[] parti = curat.split(",");
        int n = Math.min(DIMENSIUNE, parti.length);
        for (int i = 0; i < n; i++) {
            try {
                vec[i] = Double.parseDouble(parti[i].trim());
            } catch (NumberFormatException ignorat) {
                vec[i] = 0.0;
            }
        }
        return vec;
    }

    public double similaritateCosinus(double[] a, double[] b) {
        double dot = 0.0;
        int n = Math.min(a.length, b.length);
        for (int i = 0; i < n; i++) {
            dot += a[i] * b[i];
        }
        return Math.max(0.0, Math.min(1.0, dot));
    }

    /** Scor hibrid: 50% similaritate vectorială (cosine) + 50% potrivire pe rădăcini lexicale. */
    public double scorHibrid(String interogare, double[] vecInterogare, String vectorJsonDocument, String tokeniDocument) {
        double[] vecDoc = deserializeazaVector(vectorJsonDocument);
        double cos = similaritateCosinus(vecInterogare, vecDoc);

        Set<String> qTokeni = extrageTokeni(interogare).stream()
                .map(VectorizatorLocal::radacinaSimpla)
                .collect(Collectors.toSet());
        if (qTokeni.isEmpty()) {
            return 0.0;
        }
        Set<String> dTokeni = tokeniDocument == null || tokeniDocument.isBlank()
                ? Set.of()
                : Arrays.stream(tokeniDocument.split("\\s+")).collect(Collectors.toSet());

        long potriviri = qTokeni.stream()
                .filter(qt -> dTokeni.contains(qt) || dTokeni.stream().anyMatch(dt -> dt.startsWith(qt) || qt.startsWith(dt)))
                .count();
        double lexical = (double) potriviri / qTokeni.size();
        // Dacă nu există nicio potrivire lexicală semnificativă, evităm fals-pozitivele din coliziuni de hash.
        if (potriviri == 0) {
            return cos * 0.25;
        }
        return Math.min(1.0, 0.45 * cos + 0.55 * lexical);
    }

    private static void adaugaCaracteristica(double[] vec, String feat, double greutate) {
        int h = feat.hashCode();
        int idx = Math.floorMod(h, DIMENSIUNE);
        double semn = ((h >>> 16) & 1) == 0 ? 1.0 : -1.0;
        vec[idx] += semn * greutate;
    }

    private static double[] normalizeaza(double[] vec) {
        double suma = 0.0;
        for (double v : vec) {
            suma += v * v;
        }
        if (suma <= 1e-12) {
            return vec;
        }
        double norm = Math.sqrt(suma);
        for (int i = 0; i < vec.length; i++) {
            vec[i] = vec[i] / norm;
        }
        return vec;
    }

    public static String radacinaSimpla(String cuvant) {
        if (cuvant == null || cuvant.length() <= 4) {
            return cuvant == null ? "" : cuvant;
        }
        return cuvant.substring(0, Math.min(cuvant.length(), 6));
    }
}
