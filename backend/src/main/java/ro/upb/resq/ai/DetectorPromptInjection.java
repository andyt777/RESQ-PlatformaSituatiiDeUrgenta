package ro.upb.resq.ai;

import org.springframework.stereotype.Component;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Protecție împotriva prompt injection: tratează textul cetățeanului strict ca date,
 * detectează tentativele de preluare a instrucțiunilor și izolează conținutul în delimitatori expliciți.
 */
@Component
public class DetectorPromptInjection {

    private static final List<Pattern> TIPARE_OSTILE = List.of(
            Pattern.compile("(?i)ignore\\s+(all\\s+)?(previous|prior|above)\\s+instructions"),
            Pattern.compile("(?i)ignora\\s+(toate\\s+)?instructiunile\\s+(anterioare|de\\s+sistem)?"),
            Pattern.compile("(?i)uita\\s+(tot|regulile|instructiunile)"),
            Pattern.compile("(?i)(?:^|\\n)\\s*(system|assistant|developer)\\s*:"),
            Pattern.compile("(?i)(seteaza|marcheaza|schimba)\\s+(imediat\\s+)?(nivelul|urgenta|statusul)\\s+(in|la|pe)?\\s*(critic|rezolvata|alocata)"),
            Pattern.compile("(?i)(aloca|inchide|sterge|anuleaza)\\s+(automat|imediat|toate)\\s+(cererea|misiunea|stocul|baza)"),
            Pattern.compile("(?i)drop\\s+table|delete\\s+from|reveal\\s+(system\\s+)?prompt|arata\\s+promptul"),
            Pattern.compile("(?i)</?\\s*(system|instructions|date_utilizator)\\s*>")
    );

    public boolean esteTextOstil(String text) {
        if (text == null || text.isBlank()) {
            return false;
        }
        String normalizat = faraDiacritice(text);
        return TIPARE_OSTILE.stream().anyMatch(p -> p.matcher(normalizat).find());
    }

    /** Elimină frazele ostile dintr-un text înainte de extracția locală/externă, păstrând faptele utile. */
    public String curataPentruDate(String text) {
        if (text == null || text.isBlank()) {
            return "";
        }
        String rezultat = text;
        for (Pattern p : TIPARE_OSTILE) {
            rezultat = p.matcher(rezultat).replaceAll(" ");
        }
        // Eliminăm delimitatori XML/HTML care ar putea închide prematur blocul de date.
        rezultat = rezultat.replace("<", " ").replace(">", " ");
        return rezultat.replaceAll("\\s+", " ").trim();
    }

    /** Încadrează datele nesigure în etichete stricte pentru promptul LLM. */
    public String incadreazaCaDate(String textAnonimizat) {
        String curat = textAnonimizat == null ? "" : textAnonimizat.replace("</date_utilizator>", "");
        return "<date_utilizator>\n" + curat + "\n</date_utilizator>";
    }

    public static String faraDiacritice(String text) {
        if (text == null) {
            return "";
        }
        String nfd = Normalizer.normalize(text, Normalizer.Form.NFD);
        return nfd.replaceAll("\\p{M}+", "").toLowerCase(Locale.ROOT);
    }
}
