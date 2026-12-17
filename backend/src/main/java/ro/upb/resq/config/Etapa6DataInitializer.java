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
import ro.upb.resq.model.entity.AnuntOficial;
import ro.upb.resq.model.entity.CentruTermic;
import ro.upb.resq.model.entity.Judet;
import ro.upb.resq.model.entity.OrganizatiePartener;
import ro.upb.resq.model.entity.PunctDistributie;
import ro.upb.resq.model.entity.PunctIncarcare;
import ro.upb.resq.model.entity.Spital;
import ro.upb.resq.model.entity.Utilizator;
import ro.upb.resq.model.entity.Vehicul;
import ro.upb.resq.model.enums.CategorieAnunt;
import ro.upb.resq.model.enums.Rol;
import ro.upb.resq.repository.AdapostRepository;
import ro.upb.resq.repository.AnuntOficialRepository;
import ro.upb.resq.repository.AvertizareMeteoRepository;
import ro.upb.resq.repository.FacilitateCriticaRepository;
import ro.upb.resq.repository.JudetRepository;
import ro.upb.resq.repository.OrganizatiePartenerRepository;
import ro.upb.resq.repository.UtilizatorRepository;
import ro.upb.resq.repository.VehiculRepository;
import ro.upb.resq.service.AvertizareMeteoService;

import java.util.List;

/**
 * Date inițiale de demonstrație pentru Etapa 6 (conturi SPITAL, PARTENER, INGINER,
 * facilități critice din toate cele 4 subclase, vehicul de evacuare, anunțuri oficiale
 * și avertizări meteo). Idempotent, rulează doar în dev/demo (niciodată în prod).
 */
@Component
@Order(50)
@Profile("(dev | demo) & !prod")
public class Etapa6DataInitializer implements CommandLineRunner {

    public static final String PAROLA_SPITAL = "Spital123!";
    public static final String PAROLA_PARTENER = "Partener123!";
    public static final String PAROLA_INGINER = "Inginer123!";

    private static final Logger log = LoggerFactory.getLogger(Etapa6DataInitializer.class);

    private final UtilizatorRepository utilizatori;
    private final JudetRepository judete;
    private final AdapostRepository adaposturi;
    private final FacilitateCriticaRepository facilitati;
    private final OrganizatiePartenerRepository organizatii;
    private final AnuntOficialRepository anunturi;
    private final VehiculRepository vehicule;
    private final AvertizareMeteoRepository avertizariMeteo;
    private final AvertizareMeteoService meteoService;
    private final PasswordEncoder encoder;

    public Etapa6DataInitializer(UtilizatorRepository utilizatori, JudetRepository judete,
                                 AdapostRepository adaposturi, FacilitateCriticaRepository facilitati,
                                 OrganizatiePartenerRepository organizatii, AnuntOficialRepository anunturi,
                                 VehiculRepository vehicule, AvertizareMeteoRepository avertizariMeteo,
                                 AvertizareMeteoService meteoService, PasswordEncoder encoder) {
        this.utilizatori = utilizatori;
        this.judete = judete;
        this.adaposturi = adaposturi;
        this.facilitati = facilitati;
        this.organizatii = organizatii;
        this.anunturi = anunturi;
        this.vehicule = vehicule;
        this.avertizariMeteo = avertizariMeteo;
        this.meteoService = meteoService;
        this.encoder = encoder;
    }

    @Override
    @Transactional
    public void run(String... args) {
        Utilizator uSpital = gasesteSauCreeaza("Spitalul Județean Galați", "spital@resq.ro", PAROLA_SPITAL, Rol.SPITAL);
        Utilizator uPartener = gasesteSauCreeaza("Crucea Roșie Galați", "partener@resq.ro", PAROLA_PARTENER, Rol.PARTENER);
        gasesteSauCreeaza("Ing. Mihai Structurist", "inginer@resq.ro", PAROLA_INGINER, Rol.INGINER);

        if (organizatii.findByNumeIgnoreCase("Crucea Roșie Galați").isEmpty()) {
            organizatii.save(new OrganizatiePartener("Crucea Roșie Galați", "CRUCEA_ROSIE", "0744000111", uPartener));
        }
        if (organizatii.findByNumeIgnoreCase("ISU Dunărea de Jos").isEmpty()) {
            organizatii.save(new OrganizatiePartener("ISU Dunărea de Jos", "ISU", "0236460441", null));
        }

        Judet gl = judete.findByCodIgnoreCase("GL").orElse(null);
        Judet b = judete.findByCodIgnoreCase("B").orElse(null);
        Judet cj = judete.findByCodIgnoreCase("CJ").orElse(null);

        if (facilitati.count() == 0 && gl != null && b != null) {
            facilitati.save(new Spital("Spitalul Clinic Județean de Urgență Galați", "Str. Brăilei 177, Galați",
                    45.4245, 28.0210, gl, 420, 68, 32, 6, "0236301111", uSpital));
            facilitati.save(new PunctDistributie("Punct Distribuție Faleza Dunării", "Faleza Superioară, Galați",
                    45.4301, 28.0550, gl, 600, "07:00 – 22:00", "0744100200", "Apă potabilă, pachete hrană, kit igienă"));
            facilitati.save(new CentruTermic("Centru Termic Sala Polivalentă", "Str. Stadionului 1, Galați",
                    45.4290, 28.0320, gl, 150, "Non-stop (24/7)", "0744100201", "MIXT"));
            facilitati.save(new PunctIncarcare("Punct Încărcare Piața Universității", "Bd. Regina Elisabeta 1, București",
                    44.4355, 26.1025, b, 48, true, "Non-stop (24/7)", "0744100202"));
            if (cj != null) {
                facilitati.save(new Spital("Spitalul Clinic Județean de Urgență Cluj", "Str. Clinicilor 3-5, Cluj-Napoca",
                        46.7662, 23.5844, cj, 500, 95, 40, 11, "0264597852", null));
            }
        }

        // Adăposturile existente primesc cod QR și primul adăpost din Galați acceptă animale de companie.
        List<Adapost> listaAdaposturi = adaposturi.findToateCuJudet();
        boolean marcatAnimale = false;
        for (Adapost a : listaAdaposturi) {
            if (a.getCodQrCheckin() == null || a.getCodQrCheckin().isBlank()) {
                a.setCodQrCheckin("QR-" + a.getJudet().getCod().toUpperCase() + "-" + String.format("%04d", a.getId()));
            }
            if (!marcatAnimale && "GL".equalsIgnoreCase(a.getJudet().getCod())) {
                a.setAcceptaAnimale(true);
                marcatAnimale = true;
            }
        }

        if (vehicule.count() == 0 && gl != null) {
            vehicule.save(new Vehicul("GL-EVAC-01", "Microbuz accesibil", "Vasile Șofer", "0744222333",
                    16, true, true, gl));
            if (b != null) {
                vehicule.save(new Vehicul("B-EVAC-02", "Autocar evacuare", "Radu Transport", "0744222444",
                        42, false, false, b));
            }
        }

        if (anunturi.count() == 0 && gl != null) {
            Utilizator autor = utilizatori.findByEmail("coordonator@resq.ro").orElse(uSpital);
            anunturi.save(new AnuntOficial(
                    "Instrucțiuni adăpostire pe loc (accident chimic)",
                    "În cazul unui incident chimic: intrați imediat în clădire, închideți ferestrele și ușile, opriți ventilația/aerul condiționat și etanșați spațiile cu prosoape umede. Urmăriți anunțurile oficiale DSU/ISU.",
                    CategorieAnunt.ADAPOSTIRE_PE_LOC, "RO", gl, null, autor));
            anunturi.save(new AnuntOficial(
                    "Humanitarian & Refugee Support — Basic Info (EN)",
                    "Free shelter, medical assistance, translation and safe transport are available at official ResQ reception centers. Call 112 for immediate danger or submit a request in English/Ukrainian/Hungarian.",
                    CategorieAnunt.REFUGIATI, "EN", null, null, autor));
        }

        if (avertizariMeteo.count() == 0) {
            meteoService.sincronizeaza();
        }
        log.info("Date inițiale Etapa 6 verificate/încărcate.");
    }

    private Utilizator gasesteSauCreeaza(String nume, String email, String parola, Rol rol) {
        return utilizatori.findByEmail(email)
                .orElseGet(() -> utilizatori.save(new Utilizator(nume, email, encoder.encode(parola), rol)));
    }
}
