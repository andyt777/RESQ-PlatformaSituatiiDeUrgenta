package ro.upb.resq.service.strategie;

import org.springframework.stereotype.Component;
import ro.upb.resq.model.entity.CerereAjutor;
import ro.upb.resq.model.enums.Abilitate;
import ro.upb.resq.model.enums.TipIncident;

import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Registrul strategiilor de alocare per {@link TipIncident} (Pattern Strategy, IMPLEMENTARE.md — Etapa 3).
 * Formula de bază SPEC 6.4 rămâne neschimbată; strategiile pot adăuga bonusuri contextuale și preferințe
 * de abilități (ex. MEDIC la cutremur cu răniți, BARCA la inundație cu evacuare/apă).
 */
@Component
public class RegistruStrategiiAlocare {

    private final StrategieAlocare implicita;
    private final Map<TipIncident, StrategieAlocare> peTip;

    public RegistruStrategiiAlocare() {
        this.implicita = new StrategieImplicita();
        Map<TipIncident, StrategieAlocare> map = new EnumMap<>(TipIncident.class);
        map.put(TipIncident.INUNDATIE, new StrategieInundatie());
        map.put(TipIncident.CUTREMUR, new StrategieCutremur());
        map.put(TipIncident.INCENDIU, new StrategieIncendiu());
        map.put(TipIncident.EPIDEMIE, new StrategieEpidemie());
        map.put(TipIncident.ACCIDENT_CHIMIC, new StrategieAccidentChimic());
        map.put(TipIncident.REFUGIATI, new StrategieRefugiati());
        this.peTip = Map.copyOf(map);
    }

    public StrategieAlocare pentru(CerereAjutor cerere) {
        if (cerere == null || cerere.getIncident() == null || cerere.getIncident().getTip() == null) {
            return implicita;
        }
        return pentruTip(cerere.getIncident().getTip());
    }

    public StrategieAlocare pentruTip(TipIncident tip) {
        return tip == null ? implicita : peTip.getOrDefault(tip, implicita);
    }

    // ---------------------------------------------------------------- implementări concrete Strategy

    static final class StrategieImplicita implements StrategieAlocare {
        @Override
        public TipIncident tipIncident() {
            return null;
        }

        @Override
        public String nume() {
            return "Standard ResQ";
        }

        @Override
        public double ajustareScor(CerereAjutor cerere) {
            return 0.0;
        }

        @Override
        public Optional<Abilitate> abilitatePreferata(CerereAjutor cerere) {
            return cerere.isAreRaniti() ? Optional.of(Abilitate.PRIM_AJUTOR) : Optional.empty();
        }
    }

    static final class StrategieInundatie implements StrategieAlocare {
        @Override
        public TipIncident tipIncident() {
            return TipIncident.INUNDATIE;
        }

        @Override
        public String nume() {
            return "Inundație";
        }

        @Override
        public double ajustareScor(CerereAjutor cerere) {
            return cereEvacuareSauApa(cerere) && cerere.areNevoiSpeciale() ? 15.0 : 0.0;
        }

        @Override
        public String motivAjustare(CerereAjutor cerere) {
            return ajustareScor(cerere) > 0
                    ? "Bonus +15 pct: persoane vulnerabile în zonă de inundație"
                    : null;
        }

        @Override
        public Optional<Abilitate> abilitatePreferata(CerereAjutor cerere) {
            if (cereEvacuareSauApa(cerere)) {
                return Optional.of(Abilitate.BARCA);
            }
            return cerere.isAreRaniti() ? Optional.of(Abilitate.PRIM_AJUTOR) : Optional.of(Abilitate.SOFER);
        }

        @Override
        public String motivAbilitate(CerereAjutor cerere) {
            if (cereEvacuareSauApa(cerere)) {
                return "La inundație cu evacuare/apă ridicată se preferă voluntar cu abilitatea BARCA";
            }
            return StrategieAlocare.super.motivAbilitate(cerere);
        }

        private static boolean cereEvacuareSauApa(CerereAjutor cerere) {
            String d = cerere.getDescriere() == null ? "" : cerere.getDescriere().toLowerCase(Locale.ROOT);
            return d.contains("evacu") || d.contains("blocat") || d.contains("etaj") || d.contains("barc")
                    || d.contains("inund") || d.contains("viitur");
        }
    }

    static final class StrategieCutremur implements StrategieAlocare {
        @Override
        public TipIncident tipIncident() {
            return TipIncident.CUTREMUR;
        }

        @Override
        public String nume() {
            return "Cutremur";
        }

        @Override
        public double ajustareScor(CerereAjutor cerere) {
            return cerere.isAreRaniti() ? 20.0 : 0.0;
        }

        @Override
        public String motivAjustare(CerereAjutor cerere) {
            return cerere.isAreRaniti() ? "Bonus +20 pct: răniți semnalați în incident de tip cutremur" : null;
        }

        @Override
        public Optional<Abilitate> abilitatePreferata(CerereAjutor cerere) {
            return cerere.isAreRaniti() ? Optional.of(Abilitate.MEDIC) : Optional.of(Abilitate.PRIM_AJUTOR);
        }

        @Override
        public String motivAbilitate(CerereAjutor cerere) {
            return cerere.isAreRaniti()
                    ? "La cutremur cu răniți strategia prioritizează abilitatea MEDIC"
                    : "La cutremur se preferă voluntar cu PRIM_AJUTOR";
        }
    }

    static final class StrategieIncendiu implements StrategieAlocare {
        @Override
        public TipIncident tipIncident() {
            return TipIncident.INCENDIU;
        }

        @Override
        public String nume() {
            return "Incendiu";
        }

        @Override
        public double ajustareScor(CerereAjutor cerere) {
            return cerere.areNevoiSpeciale() ? 15.0 : 0.0;
        }

        @Override
        public String motivAjustare(CerereAjutor cerere) {
            return cerere.areNevoiSpeciale() ? "Bonus +15 pct: vulnerabili sau răniți în zonă de incendiu" : null;
        }

        @Override
        public Optional<Abilitate> abilitatePreferata(CerereAjutor cerere) {
            return cerere.isAreRaniti() ? Optional.of(Abilitate.MEDIC) : Optional.of(Abilitate.SOFER);
        }
    }

    static final class StrategieEpidemie implements StrategieAlocare {
        @Override
        public TipIncident tipIncident() {
            return TipIncident.EPIDEMIE;
        }

        @Override
        public String nume() {
            return "Epidemie";
        }

        @Override
        public double ajustareScor(CerereAjutor cerere) {
            return cerere.isAreVulnerabili() ? 10.0 : 0.0;
        }

        @Override
        public String motivAjustare(CerereAjutor cerere) {
            return cerere.isAreVulnerabili() ? "Bonus +10 pct: persoane vulnerabile în izolare epidemiologică" : null;
        }

        @Override
        public Optional<Abilitate> abilitatePreferata(CerereAjutor cerere) {
            return cerere.isAreRaniti() ? Optional.of(Abilitate.MEDIC) : Optional.of(Abilitate.LOGISTICA);
        }
    }

    static final class StrategieAccidentChimic implements StrategieAlocare {
        @Override
        public TipIncident tipIncident() {
            return TipIncident.ACCIDENT_CHIMIC;
        }

        @Override
        public String nume() {
            return "Accident chimic";
        }

        @Override
        public double ajustareScor(CerereAjutor cerere) {
            return cerere.areNevoiSpeciale() ? 20.0 : 0.0;
        }

        @Override
        public String motivAjustare(CerereAjutor cerere) {
            return cerere.areNevoiSpeciale() ? "Bonus +20 pct: expunere chimică cu persoane vulnerabile/rănite" : null;
        }

        @Override
        public Optional<Abilitate> abilitatePreferata(CerereAjutor cerere) {
            return Optional.of(Abilitate.MEDIC);
        }
    }

    static final class StrategieRefugiati implements StrategieAlocare {
        @Override
        public TipIncident tipIncident() {
            return TipIncident.REFUGIATI;
        }

        @Override
        public String nume() {
            return "Flux umanitar / refugiați";
        }

        @Override
        public double ajustareScor(CerereAjutor cerere) {
            return cerere.getNrPersoane() >= 5 ? 10.0 : 0.0;
        }

        @Override
        public String motivAjustare(CerereAjutor cerere) {
            return cerere.getNrPersoane() >= 5 ? "Bonus +10 pct: grup familial numeros (≥5 persoane)" : null;
        }

        @Override
        public Optional<Abilitate> abilitatePreferata(CerereAjutor cerere) {
            return cerere.isAreRaniti() ? Optional.of(Abilitate.PRIM_AJUTOR) : Optional.of(Abilitate.LOGISTICA);
        }
    }
}
