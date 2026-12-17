package ro.upb.resq.ai;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import ro.upb.resq.exception.PreaMulteCereriException;
import ro.upb.resq.model.entity.JurnalLlm;
import ro.upb.resq.repository.JurnalLlmRepository;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Punct unic de intrare pentru toate apelurile LLM (IMPLEMENTARE.md — Etapa 4):
 * anonimizează textul, verifică bugetul zilnic de cost și limita de rată per utilizator,
 * selectează furnizorul activ (Claude sau Rezervă) și jurnalizează tehnic apelul fără date personale.
 */
@Service
public class AiGatewayService {

    private final LlmProperties props;
    private final AsistentLlm claude;
    private final AsistentLlm rezerva;
    private final AnonimizatorText anonimizator;
    private final JurnalLlmRepository jurnalLlm;
    private final Clock clock;
    private final ConcurrentHashMap<String, Deque<Instant>> ferestreUtilizatori = new ConcurrentHashMap<>();

    public AiGatewayService(LlmProperties props,
                            @Qualifier("asistentLlmClaude") AsistentLlm claude,
                            @Qualifier("asistentLlmRezerva") AsistentLlm rezerva,
                            AnonimizatorText anonimizator,
                            JurnalLlmRepository jurnalLlm,
                            Clock clock) {
        this.props = props;
        this.claude = claude;
        this.rezerva = rezerva;
        this.anonimizator = anonimizator;
        this.jurnalLlm = jurnalLlm;
        this.clock = clock;
    }

    public boolean esteLlmExternActiv() {
        return props.areCheieAnthropic() && !bugetZilnicDepasit();
    }

    public String furnizorActiv() {
        return esteLlmExternActiv() ? claude.numeFurnizor() : rezerva.numeFurnizor();
    }

    public String modelActiv() {
        return esteLlmExternActiv() ? claude.numeModel() : rezerva.numeModel();
    }

    public AsistentLlm.RezultatExtragereCerere extrageCerereDinText(String textBrut, List<String> resurseDisponibile,
                                                                    String cheieRata) {
        verificaLimitaRata(cheieRata);
        String anonimizat = anonimizator.anonimizeaza(textBrut);
        return executaCuJurnal("EXTRAGE_CERERE", anonimizat.length(),
                asistent -> asistent.extrageDinText(anonimizat, resurseDisponibile));
    }

    public AsistentLlm.RezultatTraducere traduceCerereInRomana(String textBrut) {
        String anonimizat = anonimizator.anonimizeaza(textBrut);
        return executaCuJurnal("TRADUCERE_CERERE", anonimizat.length(),
                asistent -> asistent.traduceInRomana(anonimizat));
    }

    public String rezumaOperativ(String tipRezumat, String contextFapteJson, String cheieRata) {
        verificaLimitaRata(cheieRata);
        String anonimizat = anonimizator.anonimizeaza(contextFapteJson);
        return executaCuJurnal("REZUMAT_" + tipRezumat, anonimizat.length(),
                asistent -> asistent.genereazaRezumatText(tipRezumat, anonimizat));
    }

    public String raspundeCopilot(String intrebare, String contextFapteSiFragmenteJson, String cheieRata) {
        verificaLimitaRata(cheieRata);
        String intrebareAnon = anonimizator.anonimizeaza(intrebare);
        String contextAnon = anonimizator.anonimizeaza(contextFapteSiFragmenteJson);
        return executaCuJurnal("COPILOT", intrebareAnon.length() + contextAnon.length(),
                asistent -> asistent.raspundeCopilot(intrebareAnon, contextAnon));
    }

    public long apeluriAzi() {
        LocalDateTime startZi = LocalDateTime.now(clock).toLocalDate().atStartOfDay();
        return jurnalLlm.countByCreatLaAfter(startZi);
    }

    public int bugetZilnic() {
        return props.getBugetZilnicApeluri();
    }

    private boolean bugetZilnicDepasit() {
        LocalDateTime startZi = LocalDateTime.now(clock).toLocalDate().atStartOfDay();
        long externeAzi = jurnalLlm.countByFurnizorAndCreatLaAfter("CLAUDE", startZi);
        return externeAzi >= props.getBugetZilnicApeluri();
    }

    private void verificaLimitaRata(String cheie) {
        if (cheie == null || cheie.isBlank() || props.getLimitaPeMinutUtilizator() <= 0) {
            return;
        }
        Instant acum = clock.instant();
        Instant limita = acum.minus(Duration.ofMinutes(1));
        Deque<Instant> coada = ferestreUtilizatori.computeIfAbsent(cheie, k -> new ArrayDeque<>());
        synchronized (coada) {
            while (!coada.isEmpty() && coada.peekFirst().isBefore(limita)) {
                coada.pollFirst();
            }
            if (coada.size() >= props.getLimitaPeMinutUtilizator()) {
                throw new PreaMulteCereriException(
                        "Prea multe cereri către asistentul AI în ultimul minut. Încearcă din nou în câteva secunde.");
            }
            coada.addLast(acum);
        }
    }

    private <T> T executaCuJurnal(String operatie, int lungimeIntrare, java.util.function.Function<AsistentLlm, T> apel) {
        AsistentLlm ales = esteLlmExternActiv() ? claude : rezerva;
        long start = System.nanoTime();
        boolean succes = true;
        String eroare = null;
        try {
            return apel.apply(ales);
        } catch (RuntimeException ex) {
            succes = false;
            eroare = ex.getMessage() == null ? ex.getClass().getSimpleName()
                    : ex.getMessage().substring(0, Math.min(280, ex.getMessage().length()));
            if (ales.esteExtern()) {
                return apel.apply(rezerva);
            }
            throw ex;
        } finally {
            long durataMs = Math.max(1, (System.nanoTime() - start) / 1_000_000L);
            int tokeniIn = Math.max(1, lungimeIntrare / 4);
            jurnalLlm.save(new JurnalLlm(
                    operatie,
                    ales.numeFurnizor(),
                    ales.numeModel(),
                    tokeniIn,
                    0,
                    durataMs,
                    succes,
                    eroare,
                    LocalDateTime.now(clock)
            ));
        }
    }

    /** Util în teste pentru a goli contoarele de rată per utilizator. */
    public void reseteazaLimite() {
        ferestreUtilizatori.clear();
    }
}
