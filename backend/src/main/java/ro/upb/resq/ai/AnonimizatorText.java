package ro.upb.resq.ai;

import org.springframework.stereotype.Component;

import java.util.regex.Pattern;

/**
 * Anonimizează textele înainte de a fi trimise către un furnizor LLM extern sau indexate
 * în rapoarte post-incident (IMPLEMENTARE.md — Etapa 4): elimină telefoane, email-uri, CNP,
 * adrese exacte și nume proprii declarate.
 */
@Component
public class AnonimizatorText {

    private static final Pattern TELEFON = Pattern.compile(
            "(?i)(?:\\+40|0040|0)\\s*7\\d{2}[\\s.-]?\\d{3}[\\s.-]?\\d{3}|\\b\\d{10}\\b");
    private static final Pattern EMAIL = Pattern.compile(
            "[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}");
    private static final Pattern CNP = Pattern.compile("\\b[1-8]\\d{12}\\b");
    private static final Pattern ADRESA_EXACTA = Pattern.compile(
            "(?iu)\\b(?:str\\.?|strada|bd\\.?|bulevardul|calea|aleea|sos\\.?|soseaua|șoseaua)\\s+"
                    + "[\\p{L}0-9 .'-]{2,45}?(?:,?\\s*(?:nr\\.?|numarul|numărul|bl\\.?|bloc|sc\\.?|ap\\.?)\\s*[A-Za-z0-9-]+)+");
    private static final Pattern NUME_DECLARAT = Pattern.compile(
            "(?iu)\\b(ma numesc|mă numesc|numele meu este|sunt|dl\\.?|dna\\.?|domnul|doamna|raportor:|beneficiar:)\\s+"
                    + "([A-ZĂÂÎȘȚ][a-zăâîșț-]+(?:\\s+[A-ZĂÂÎȘȚ][a-zăâîșț-]+){1,2})");

    public String anonimizeaza(String text) {
        if (text == null || text.isBlank()) {
            return "";
        }
        String rezultat = TELEFON.matcher(text).replaceAll("[TELEFON]");
        rezultat = EMAIL.matcher(rezultat).replaceAll("[EMAIL]");
        rezultat = CNP.matcher(rezultat).replaceAll("[CNP]");
        rezultat = ADRESA_EXACTA.matcher(rezultat).replaceAll("[ADRESA]");
        rezultat = NUME_DECLARAT.matcher(rezultat).replaceAll("$1 [NUME]");
        return rezultat.trim();
    }
}
