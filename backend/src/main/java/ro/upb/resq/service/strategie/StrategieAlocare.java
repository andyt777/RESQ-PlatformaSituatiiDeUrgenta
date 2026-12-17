package ro.upb.resq.service.strategie;

import ro.upb.resq.model.entity.CerereAjutor;
import ro.upb.resq.model.enums.Abilitate;
import ro.upb.resq.model.enums.TipIncident;

import java.util.Optional;

/**
 * Pattern Strategy (IMPLEMENTARE.md — Etapa 3): fiecare tip de incident poate avea propria strategie
 * de prioritizare (ajustare peste formula de bază SPEC 6.4) și selecție a abilității voluntarului.
 */
public interface StrategieAlocare {

    /** Tipul de incident pentru care se aplică strategia, sau {@code null} pentru strategia implicită. */
    TipIncident tipIncident();

    /** Denumire lizibilă, afișată coordonatorului în explicațiile scorului și ale alocării. */
    String nume();

    /** Bonus suplimentar față de formula de bază SPEC 6.4 (0 pentru strategia implicită). */
    double ajustareScor(CerereAjutor cerere);

    /** Explicația ajustării (dacă {@link #ajustareScor(CerereAjutor)} > 0). */
    default String motivAjustare(CerereAjutor cerere) {
        return null;
    }

    /** Abilitatea preferată de strategie pentru voluntarul propus (ex. MEDIC la cutremur, BARCA la inundație). */
    Optional<Abilitate> abilitatePreferata(CerereAjutor cerere);

    /** Eticheta motivului pentru abilitatea preferată. */
    default String motivAbilitate(CerereAjutor cerere) {
        return abilitatePreferata(cerere)
                .map(ab -> "Strategia " + nume() + " preferă abilitatea " + ab)
                .orElse(null);
    }
}
