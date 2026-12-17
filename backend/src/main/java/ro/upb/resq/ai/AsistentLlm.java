package ro.upb.resq.ai;

import java.util.List;

/**
 * Contract comun pentru asistența LLM din ResQ (IMPLEMENTARE.md — Etapa 4).
 * Furnizorul este interschimbabil: implementarea principală apelează Anthropic Claude
 * prin HTTP, iar rezerva rulează local, determinist, fără cheie API.
 * LLM-ul doar extrage, traduce, rezumă și sugerează — nu are niciodată permisiuni de scriere.
 */
public interface AsistentLlm {

    String numeFurnizor();

    String numeModel();

    boolean esteExtern();

    RezultatExtragereCerere extrageDinText(String textAnonimizat, List<String> resurseDisponibile);

    RezultatTraducere traduceInRomana(String textAnonimizat);

    String genereazaRezumatText(String tipRezumat, String contextFapteJson);

    String raspundeCopilot(String intrebareUtilizator, String contextFapteSiFragmenteJson);

    record ResursaExtrasa(String numeResursa, int cantitate) {
    }

    record RezultatExtragereCerere(
            Integer nrPersoane,
            boolean areRaniti,
            boolean areVulnerabili,
            String nivelSugerat,
            List<ResursaExtrasa> resurse,
            String limbaDetectata,
            boolean promptInjectionDetectat,
            String furnizor,
            String notaGrivei
    ) {
    }

    record RezultatTraducere(
            String limbaDetectata,
            String traducereRo,
            boolean tradus,
            String furnizor
    ) {
    }
}
