package ro.upb.resq.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import ro.upb.resq.model.entity.Adapost;
import ro.upb.resq.model.entity.CerereAjutor;
import ro.upb.resq.model.entity.Incident;
import ro.upb.resq.model.entity.Judet;
import ro.upb.resq.model.entity.LotStoc;
import ro.upb.resq.model.entity.MiscareStoc;
import ro.upb.resq.model.entity.Misiune;
import ro.upb.resq.model.entity.Resursa;
import ro.upb.resq.model.entity.ResursaCeruta;
import ro.upb.resq.model.entity.Stoc;
import ro.upb.resq.model.entity.Utilizator;
import ro.upb.resq.model.entity.Voluntar;
import ro.upb.resq.model.entity.ZonaHarta;
import ro.upb.resq.model.enums.Abilitate;
import ro.upb.resq.model.enums.NivelUrgenta;
import ro.upb.resq.model.enums.Rol;
import ro.upb.resq.model.enums.StareVerificare;
import ro.upb.resq.model.enums.StatusCerere;
import ro.upb.resq.model.enums.StatusMisiune;
import ro.upb.resq.model.enums.TipIncident;
import ro.upb.resq.model.enums.TipMiscare;
import ro.upb.resq.model.enums.TipZonaHarta;
import ro.upb.resq.repository.AdapostRepository;
import ro.upb.resq.repository.CerereAjutorRepository;
import ro.upb.resq.repository.IncidentRepository;
import ro.upb.resq.repository.JudetRepository;
import ro.upb.resq.repository.LotStocRepository;
import ro.upb.resq.repository.MiscareStocRepository;
import ro.upb.resq.repository.MisiuneRepository;
import ro.upb.resq.repository.ResursaRepository;
import ro.upb.resq.repository.StocRepository;
import ro.upb.resq.repository.UtilizatorRepository;
import ro.upb.resq.repository.VoluntarRepository;
import ro.upb.resq.repository.ZonaHartaRepository;
import ro.upb.resq.service.GeneratorCoduri;
import ro.upb.resq.service.GeometrieUtil;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * Încarcă datele de test (profilurile dev și demo), doar dacă baza nu are încă utilizatori.
 * Județele și tipurile de resurse vin din migrarea V2, nu de aici.
 * Nu rulează niciodată cu profilul prod activ, nici dacă dev/demo e activat din greșeală alături de el:
 * conturile de test au parole publice (README).
 */
@Component
@Order(1)
@Profile("(dev | demo) & !prod")
public class DataInitializer implements CommandLineRunner {

    /** Parolele conturilor de test (documentate în README). Doar pentru dev/demo. */
    public static final String PAROLA_ADMIN = "Admin123!";
    public static final String PAROLA_COORDONATOR = "Coord123!";
    public static final String PAROLA_VOLUNTAR = "Volunt123!";
    /** Codul de confirmare al cererilor de test, ca fluxul de finalizare să poată fi demonstrat. */
    public static final String COD_CONFIRMARE_TEST = "123456";

    private static final Logger log = LoggerFactory.getLogger(DataInitializer.class);

    private final UtilizatorRepository utilizatori;
    private final JudetRepository judete;
    private final AdapostRepository adaposturi;
    private final ResursaRepository resurse;
    private final StocRepository stocuri;
    private final MiscareStocRepository miscari;
    private final VoluntarRepository voluntari;
    private final CerereAjutorRepository cereri;
    private final MisiuneRepository misiuni;
    private final IncidentRepository incidente;
    private final ZonaHartaRepository zone;
    private final LotStocRepository loturi;
    private final PasswordEncoder encoder;
    private final GeneratorCoduri generator;

    public DataInitializer(UtilizatorRepository utilizatori, JudetRepository judete,
                           AdapostRepository adaposturi, ResursaRepository resurse,
                           StocRepository stocuri, MiscareStocRepository miscari,
                           VoluntarRepository voluntari, CerereAjutorRepository cereri,
                           MisiuneRepository misiuni, IncidentRepository incidente,
                           ZonaHartaRepository zone, LotStocRepository loturi,
                           PasswordEncoder encoder, GeneratorCoduri generator) {
        this.utilizatori = utilizatori;
        this.judete = judete;
        this.adaposturi = adaposturi;
        this.resurse = resurse;
        this.stocuri = stocuri;
        this.miscari = miscari;
        this.voluntari = voluntari;
        this.cereri = cereri;
        this.misiuni = misiuni;
        this.incidente = incidente;
        this.zone = zone;
        this.loturi = loturi;
        this.encoder = encoder;
        this.generator = generator;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (utilizatori.count() > 0) {
            log.info("Datele de test există deja; nu se încarcă din nou.");
            return;
        }
        utilizator("Administrator ResQ", "admin@resq.ro", PAROLA_ADMIN, Rol.ADMIN);
        Utilizator coordonator = utilizator("Ioana Coordonator", "coordonator@resq.ro",
                PAROLA_COORDONATOR, Rol.COORDONATOR);
        // Etapa 2: coordonatorul demo gestionează județele de demonstrație GL, B și CJ.
        coordonator.inlocuiesteJudete(Set.of(judet("GL"), judet("B"), judet("CJ")));
        utilizatori.save(coordonator);

        List<Adapost> adaposturiGl = incarcaAdaposturi();
        List<Voluntar> voluntariGl = incarcaVoluntari();
        incarcaCereri(adaposturiGl, voluntariGl, coordonator);
        incarcaIncidentDemo(coordonator);

        log.info("Date de test încărcate: {} utilizatori, {} adăposturi, {} stocuri, {} cereri.",
                utilizatori.count(), adaposturi.count(), stocuri.count(), cereri.count());
    }

    // ---------- utilizatori și voluntari ----------

    private Utilizator utilizator(String nume, String email, String parola, Rol rol) {
        return utilizatori.save(new Utilizator(nume, email, encoder.encode(parola), rol));
    }

    /** Creează 7 voluntari; returnează doar pe cei din Galați (folosiți la cererile alocate). */
    private List<Voluntar> incarcaVoluntari() {
        List<Voluntar> galati = new ArrayList<>();
        galati.add(voluntar("Andrei Popescu", "voluntar@resq.ro", "GL", "0722111222",
                EnumSet.of(Abilitate.SOFER, Abilitate.PRIM_AJUTOR, Abilitate.BARCA)));
        galati.add(voluntar("Maria Ionescu", "voluntar2@resq.ro", "GL", "0733222333",
                EnumSet.of(Abilitate.PRIM_AJUTOR, Abilitate.MEDIC)));
        galati.add(voluntar("Mihai Stan", "voluntar3@resq.ro", "GL", "0744333444",
                EnumSet.of(Abilitate.SOFER, Abilitate.LOGISTICA)));
        galati.add(voluntar("Elena Dumitru", "voluntar4@resq.ro", "GL", "0755444555",
                EnumSet.of(Abilitate.LOGISTICA, Abilitate.BARCA)));
        voluntar("Radu Georgescu", "voluntar5@resq.ro", "B", "0766555666",
                EnumSet.of(Abilitate.SOFER, Abilitate.MEDIC));
        voluntar("Ana Constantin", "voluntar6@resq.ro", "B", "0777666777",
                EnumSet.of(Abilitate.PRIM_AJUTOR, Abilitate.LOGISTICA));
        voluntar("Vlad Mureșan", "voluntar7@resq.ro", "CJ", "0788777888",
                EnumSet.of(Abilitate.SOFER, Abilitate.PRIM_AJUTOR, Abilitate.MEDIC));
        return galati;
    }

    private Voluntar voluntar(String nume, String email, String codJudet, String telefon,
                              Set<Abilitate> abilitati) {
        Utilizator cont = utilizator(nume, email, PAROLA_VOLUNTAR, Rol.VOLUNTAR);
        return voluntari.save(new Voluntar(cont, judet(codJudet), telefon, abilitati));
    }

    // ---------- adăposturi și stocuri ----------

    /** Creează 9 adăposturi în GL, B și CJ, cu stocuri; returnează adăposturile din Galați. */
    private List<Adapost> incarcaAdaposturi() {
        List<Adapost> galati = new ArrayList<>();
        galati.add(adapost("Sala Sporturilor Dunărea", "Str. Brăilei 1, Galați", 45.4353, 28.0080, 300, 120, "GL"));
        galati.add(adapost("Liceul Teoretic Dunărea", "Str. Domnească 61, Galați", 45.4445, 28.0434, 150, 40, "GL"));
        galati.add(adapost("Școala Gimnazială nr. 5 Tecuci", "Str. Gării 10, Tecuci", 45.8492, 27.4300, 120, 0, "GL"));
        galati.add(adapost("Căminul Cultural Șendreni", "Str. Principală 2, Șendreni", 45.4005, 27.9150, 80, 75, "GL"));
        adapost("Sala Polivalentă București", "Calea Piscului 10, București", 44.4100, 26.1050, 500, 60, "B");
        adapost("Colegiul Național Sf. Sava", "Str. General Berthelot 23, București", 44.4370, 26.0960, 200, 0, "B");
        adapost("Romexpo", "Bd. Expoziției 2, București", 44.4780, 26.0700, 400, 150, "B");
        adapost("Sala Polivalentă Cluj", "Aleea Stadionului 4, Cluj-Napoca", 46.7686, 23.5714, 350, 30, "CJ");
        adapost("Liceul Avram Iancu", "Str. Onisifor Ghibu 23, Cluj-Napoca", 46.7700, 23.6000, 120, 0, "CJ");
        return galati;
    }

    private Adapost adapost(String nume, String adresa, double lat, double lon,
                            int capacitate, int ocupare, String codJudet) {
        Adapost adapost = adaposturi.save(
                new Adapost(nume, adresa, lat, lon, capacitate, ocupare, judet(codJudet)));
        int index = 0;
        for (Resursa resursa : resurse.findAll()) {
            int cantitate = cantitateInitiala(resursa, capacitate, index++);
            Stoc salvat = stocuri.save(new Stoc(adapost, resursa, cantitate));
            if (resursa.estePerisabila() && cantitate > 0) {
                int lot1 = Math.max(1, cantitate / 3);
                int lot2 = cantitate - lot1;
                java.time.LocalDate azi = java.time.LocalDate.now();
                loturi.save(new LotStoc(salvat, "LOT-" + adapost.getId() + "-A", lot1, azi.plusDays(5)));
                if (lot2 > 0) {
                    loturi.save(new LotStoc(salvat, "LOT-" + adapost.getId() + "-B", lot2, azi.plusDays(60)));
                }
            }
        }
        return adapost;
    }

    /**
     * Cantitate deterministă, proporțională cu capacitatea. Adăposturile mici
     * pornesc cu unele resurse sub prag, ca alertele să aibă ce semnala.
     */
    private int cantitateInitiala(Resursa resursa, int capacitate, int index) {
        int multiplicator = (capacitate < 100 && index % 3 == 0) ? 0 : 2 + index % 3;
        return Math.max(resursa.getPragAlerta() / 2, resursa.getPragAlerta() * multiplicator);
    }

    // ---------- cereri și misiuni ----------

    private void incarcaCereri(List<Adapost> adaposturiGl, List<Voluntar> voluntariGl,
                               Utilizator coordonator) {
        Resursa apa = resursa("Apă potabilă");
        Resursa conserve = resursa("Conserve");
        Resursa trusa = resursa("Trusă de prim ajutor");
        Resursa patura = resursa("Pătură");
        Resursa kit = resursa("Kit de igienă");

        // NOUA: în coadă, de alocat.
        cerere("Apa crește în curte, suntem blocați la etaj cu doi copii", "Str. Siderurgiștilor 12, Galați",
                45.4410, 28.0210, 4, true, false, NivelUrgenta.CRITIC, "GL", 35, apa, 40);
        cerere("Bunicul a căzut și sângerează la picior, nu putem ieși din casă", "Str. Traian 80, Galați",
                45.4300, 28.0350, 2, true, true, NivelUrgenta.CRITIC, "GL", 20, trusa, 1);
        cerere("Nu mai avem apă potabilă de două zile", "Str. Brăilei 150, Galați",
                45.4380, 28.0120, 5, false, false, NivelUrgenta.RIDICAT, "GL", 90, apa, 60);
        cerere("Familie evacuată, avem nevoie de mâncare", "Str. Gării 3, Tecuci",
                45.8470, 27.4320, 6, true, false, NivelUrgenta.RIDICAT, "GL", 120, conserve, 30);
        cerere("Avem nevoie de pături pentru noapte", "Str. Principală 15, Șendreni",
                45.4020, 27.9170, 3, false, false, NivelUrgenta.MEDIU, "GL", 200, patura, 3);
        cerere("Produse de igienă pentru o familie", "Str. Domnească 100, Galați",
                45.4460, 28.0400, 4, false, false, NivelUrgenta.SCAZUT, "GL", 300, kit, 2);
        cerere("Bătrână singură, fără apă și mâncare", "Str. Oțelarilor 5, Galați",
                45.4500, 28.0300, 1, true, false, NivelUrgenta.RIDICAT, "GL", 45, conserve, 5);
        cerere("Pivnița inundată, cerem apă și pături", "Str. Basarabiei 20, Galați",
                45.4350, 28.0450, 3, false, false, NivelUrgenta.MEDIU, "GL", 150, patura, 2);
        cerere("Apartament afectat de cutremur, avem nevoie de apă", "Bd. Unirii 10, București",
                44.4270, 26.1030, 2, false, false, NivelUrgenta.MEDIU, "B", 60, apa, 20);
        cerere("Copil cu febră, avem nevoie de trusă medicală", "Str. Horea 5, Cluj-Napoca",
                46.7730, 23.5850, 3, true, false, NivelUrgenta.RIDICAT, "CJ", 30, trusa, 1);

        // ALOCATA: misiune activă, voluntar indisponibil.
        CerereAjutor c1 = cerere("Familie cu bebeluș, fără apă", "Str. Brăilei 200, Galați",
                45.4390, 28.0050, 3, true, false, NivelUrgenta.RIDICAT, "GL", 180, apa, 30);
        aloca(c1, adaposturiGl.get(0), voluntariGl.get(1), StatusMisiune.ACTIVA, coordonator);
        CerereAjutor c2 = cerere("Două persoane fără mâncare", "Str. Traian 10, Galați",
                45.4320, 28.0300, 2, false, false, NivelUrgenta.MEDIU, "GL", 240, conserve, 10);
        aloca(c2, adaposturiGl.get(1), voluntariGl.get(2), StatusMisiune.ACTIVA, coordonator);

        // IN_LIVRARE.
        CerereAjutor c3 = cerere("Rănit ușor, avem nevoie de trusă", "Str. Gării 20, Tecuci",
                45.8480, 27.4280, 1, false, true, NivelUrgenta.RIDICAT, "GL", 100, trusa, 1);
        aloca(c3, adaposturiGl.get(0), voluntariGl.get(0), StatusMisiune.IN_LIVRARE, coordonator);

        // REZOLVATA: misiuni finalizate (voluntarii redevin disponibili).
        for (int i = 0; i < 3; i++) {
            CerereAjutor rezolvata = cerere("Cerere rezolvată de test nr. " + (i + 1),
                    "Str. Brăilei " + (30 + i) + ", Galați", 45.4360 + i * 0.002, 28.0100,
                    2 + i, false, false, NivelUrgenta.MEDIU, "GL", 1440 + i * 60, apa, 10);
            aloca(rezolvata, adaposturiGl.get(0), voluntariGl.get(3), StatusMisiune.FINALIZATA, coordonator);
        }
    }

    private CerereAjutor cerere(String descriere, String adresa, double lat, double lon,
                                int nrPersoane, boolean vulnerabili, boolean raniti,
                                NivelUrgenta nivel, String codJudet, int minuteInUrma,
                                Resursa resursa, int cantitate) {
        CerereAjutor cerere = new CerereAjutor(codUrmarireUnic(), encoder.encode(COD_CONFIRMARE_TEST),
                descriere, adresa, lat, lon, nrPersoane, vulnerabili, raniti, nivel, judet(codJudet));
        cerere.setDataCreare(LocalDateTime.now().minusMinutes(minuteInUrma));
        cerere.adaugaResursaCeruta(resursa, cantitate);
        return cereri.save(cerere);
    }

    /** Alocare directă pentru datele de test: scade stocul și creează misiunea în statusul dat. */
    private void aloca(CerereAjutor cerere, Adapost adapost, Voluntar voluntar,
                       StatusMisiune statusMisiune, Utilizator coordonator) {
        for (ResursaCeruta rc : cerere.getResurseCerute()) {
            Stoc stoc = stocuri.findByAdapostIdAndResursaId(adapost.getId(), rc.getResursa().getId())
                    .orElseThrow();
            stoc.setCantitate(stoc.getCantitate() - rc.getCantitate());
            miscari.save(new MiscareStoc(stoc, TipMiscare.IESIRE, rc.getCantitate(), coordonator));
        }
        Misiune misiune = new Misiune(voluntar, cerere, adapost);
        misiune.setStatus(statusMisiune);
        if (statusMisiune == StatusMisiune.FINALIZATA) {
            LocalDateTime rezolvare = cerere.getDataCreare().plusHours(3);
            misiune.setDataFinalizare(rezolvare);
            cerere.setDataRezolvare(rezolvare);
            cerere.setStatus(StatusCerere.REZOLVATA);
        } else {
            voluntar.setDisponibil(false);
            cerere.setStatus(statusMisiune == StatusMisiune.IN_LIVRARE
                    ? StatusCerere.IN_LIVRARE : StatusCerere.ALOCATA);
        }
        if (statusMisiune == StatusMisiune.IN_LIVRARE || statusMisiune == StatusMisiune.FINALIZATA) {
            cerere.setStareVerificare(StareVerificare.CONFIRMATA_TEREN);
        }
        misiuni.save(misiune);
    }

    /**
     * Incident demo activ în Galați (Etapa 2): acoperă Galați, Șendreni, Slobozia Conachi și Pechea,
     * astfel încât Harta incidentelor să afișeze imediat zone desenate și „Zone tăcute” (ex. Pechea).
     */
    private void incarcaIncidentDemo(Utilizator coordonator) {
        String poligonGalati = """
                {"type":"Polygon","coordinates":[[[27.65,45.36],[28.12,45.36],[28.12,45.72],[27.65,45.72],[27.65,45.36]]]}""";
        Incident incident = incidente.save(new Incident(
                TipIncident.INUNDATIE,
                "Inundații Galați — bazinul Siret–Prut",
                "Viitură cu acumulări de apă în zona de vest a municipiului Galați și localitățile limitrofe.",
                judet("GL"),
                poligonGalati,
                coordonator));

        zone.save(new ZonaHarta(
                TipZonaHarta.INUNDATA,
                "Lunca Siretului — Șendreni",
                "Zonă cu nivel ridicat al apei, acces doar cu vehicule înalte.",
                """
                {"type":"Polygon","coordinates":[[[27.88,45.38],[27.97,45.38],[27.97,45.43],[27.88,45.43],[27.88,45.38]]]}""",
                incident));
        zone.save(new ZonaHarta(
                TipZonaHarta.DRUM_BLOCAT,
                "DN25 Șendreni – Galați",
                "Trafic întrerupt temporar din cauza apei pe carosabil.",
                """
                {"type":"LineString","coordinates":[[27.915,45.402],[27.960,45.415],[27.995,45.428]]}""",
                incident));

        for (CerereAjutor cerere : cereri.findAll()) {
            if ("GL".equals(cerere.getJudet().getCod())
                    && GeometrieUtil.punctInPoligon(cerere.getLatitudine(), cerere.getLongitudine(), poligonGalati)) {
                cerere.setIncident(incident);
            }
        }
    }

    // ---------- utilitare ----------

    private String codUrmarireUnic() {
        String cod;
        do {
            cod = generator.codUrmarire();
        } while (cereri.existsByCodUrmarire(cod));
        return cod;
    }

    private Judet judet(String cod) {
        return judete.findByCod(cod)
                .orElseThrow(() -> new IllegalStateException("Județ lipsă în migrarea V2: " + cod));
    }

    private Resursa resursa(String nume) {
        return resurse.findByNume(nume)
                .orElseThrow(() -> new IllegalStateException("Resursă lipsă în migrarea V2: " + nume));
    }
}
