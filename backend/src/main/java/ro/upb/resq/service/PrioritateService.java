package ro.upb.resq.service;

import jakarta.validation.ValidationException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ro.upb.resq.config.PondereScor;
import ro.upb.resq.model.dto.CerereCoadaDto;
import ro.upb.resq.model.entity.CerereAjutor;
import ro.upb.resq.model.enums.NivelUrgenta;
import ro.upb.resq.model.enums.StatusCerere;
import ro.upb.resq.repository.CerereAjutorRepository;
import ro.upb.resq.repository.CerereSpecificatii;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;

/** Scorul de prioritate și coada cererilor (SPEC 6.4). Scorul se recalculează la fiecare citire. */
@Service
public class PrioritateService {

    private final CerereAjutorRepository cereri;
    private final Clock clock;
    private final ScopingJudetService scoping;

    @Autowired
    public PrioritateService(CerereAjutorRepository cereri, Clock clock, ScopingJudetService scoping) {
        this.cereri = cereri;
        this.clock = clock;
        this.scoping = scoping;
    }

    public PrioritateService(CerereAjutorRepository cereri, Clock clock) {
        this(cereri, clock, null);
    }

    /** scor = 100·N + 5·min(P, 20) + 30·V + T/10 */
    public double scor(CerereAjutor cerere, LocalDateTime acum) {
        int n = cerere.getNivelUrgenta().getPondere();
        int p = Math.min(cerere.getNrPersoane(), PondereScor.MAXIM_PERSOANE);
        int v = cerere.areNevoiSpeciale() ? 1 : 0;
        long t = minuteAsteptare(cerere, acum);
        return PondereScor.NIVEL * n + PondereScor.PERSOANE * p + PondereScor.VULNERABILI * v
                + (double) t / PondereScor.MINUTE_PE_PUNCT;
    }

    /** Minutele de la creare; niciodată negative (ceasuri desincronizate). */
    public long minuteAsteptare(CerereAjutor cerere, LocalDateTime acum) {
        return Math.max(0, cerere.timpAsteptare(acum).toMinutes());
    }

    /**
     * Cererile active, de la cea mai urgentă la cea mai puțin urgentă.
     * Implicit doar cele NOUA (cele care așteaptă alocare); statusul poate fi schimbat din filtru.
     */
    @Transactional(readOnly = true)
    public List<CerereCoadaDto> coada(String judetCod, NivelUrgenta nivel, StatusCerere status) {
        LocalDateTime acum = LocalDateTime.now(clock);
        StatusCerere statusCautat = status == null ? StatusCerere.NOUA : status;
        if (!statusCautat.esteActiva()) {
            throw new ValidationException("status: coada conține doar cereri active (NOUA, ALOCATA, IN_LIVRARE)");
        }
        List<CerereAjutor> candidati;
        if (scoping != null) {
            Set<String> judetePermise = scoping.rezolvaFiltruJudet(judetCod);
            candidati = cereri.findAll(CerereSpecificatii.active()
                    .and(CerereSpecificatii.dinJudete(judetePermise))
                    .and(CerereSpecificatii.cuNivel(nivel)));
        } else {
            candidati = cereri.findAll(CerereSpecificatii.active()
                    .and(CerereSpecificatii.dinJudet(judetCod == null ? null : judetCod.trim().toUpperCase()))
                    .and(CerereSpecificatii.cuNivel(nivel)));
        }

        // Scorul se calculează o singură dată pe cerere (HashMap), nu la fiecare comparație.
        Map<Long, Double> scoruri = new HashMap<>();
        candidati.forEach(c -> scoruri.put(c.getId(), scor(c, acum)));
        // Scor descrescător; la scor egal, cererea mai veche întâi (apoi id-ul, ca ordinea să fie stabilă).
        PriorityQueue<CerereAjutor> coada = new PriorityQueue<>(
                Comparator.comparingDouble((CerereAjutor c) -> scoruri.get(c.getId())).reversed()
                        .thenComparing(CerereAjutor::getDataCreare)
                        .thenComparing(CerereAjutor::getId));
        coada.addAll(candidati);

        eliminaCuAltStatus(coada, statusCautat);

        List<CerereCoadaDto> ordonate = new ArrayList<>(coada.size());
        while (!coada.isEmpty()) {
            CerereAjutor urmatoarea = coada.poll(); // poll() scoate mereu scorul maxim
            ordonate.add(CerereCoadaDto.din(urmatoarea, scoruri.get(urmatoarea.getId()),
                    minuteAsteptare(urmatoarea, acum)));
        }
        return ordonate;
    }

    /**
     * Parcurge coada și scoate, în timpul parcurgerii, cererile active cu alt status decât cel cerut
     * (implicit: scoate ALOCATA și IN_LIVRARE, rămân cele care așteaptă). Iterator.remove() este singurul mod sigur de a
     * modifica o colecție în timp ce o parcurgi (altfel: ConcurrentModificationException).
     */
    static void eliminaCuAltStatus(PriorityQueue<CerereAjutor> coada, StatusCerere status) {
        Iterator<CerereAjutor> iterator = coada.iterator();
        while (iterator.hasNext()) {
            if (iterator.next().getStatus() != status) {
                iterator.remove();
            }
        }
    }
}
