package ro.upb.resq.service;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import ro.upb.resq.exception.VoluntarIndisponibilException;
import ro.upb.resq.model.entity.Adapost;
import ro.upb.resq.model.entity.CerereAjutor;
import ro.upb.resq.model.entity.Utilizator;
import ro.upb.resq.model.entity.Voluntar;
import ro.upb.resq.model.enums.NivelUrgenta;
import ro.upb.resq.model.enums.StatusMisiune;
import ro.upb.resq.repository.AdapostRepository;
import ro.upb.resq.repository.CerereAjutorRepository;
import ro.upb.resq.repository.JudetRepository;
import ro.upb.resq.repository.MisiuneRepository;
import ro.upb.resq.repository.ResursaRepository;
import ro.upb.resq.repository.UtilizatorRepository;
import ro.upb.resq.repository.VoluntarRepository;
import ro.upb.resq.security.UtilizatorAutentificat;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Doi coordonatori confirmă simultan două cereri diferite cu ACELAȘI voluntar.
 * Exact una trebuie să reușească; cealaltă vede voluntarul deja ocupat (409).
 * Fără blocări luate înainte de orice citire, ambele ar reuși (voluntar cu două misiuni).
 */
@SpringBootTest
@ActiveProfiles("test")
@TestPropertySource(properties = "spring.datasource.url=jdbc:h2:mem:resq_alocare_concurenta;MODE=PostgreSQL;"
        + "DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1;LOCK_TIMEOUT=10000")
class AlocareConcurentaTest {

    private static final int RUNDE = 5;

    @Autowired private AlocareService alocare;
    @Autowired private UtilizatorRepository utilizatori;
    @Autowired private VoluntarRepository voluntari;
    @Autowired private AdapostRepository adaposturi;
    @Autowired private CerereAjutorRepository cereri;
    @Autowired private JudetRepository judete;
    @Autowired private ResursaRepository resurse;
    @Autowired private MisiuneRepository misiuni;
    @Autowired private ro.upb.resq.repository.StocRepository stocuri;

    @Test
    void acelasiVoluntarNuPrimesteDouaMisiuniSimultane() throws Exception {
        var gl = judete.findByCod("GL").orElseThrow();
        var apa = resurse.findByNume("Apă potabilă").orElseThrow();
        Utilizator coordNou = new Utilizator("Coord", "coord-alocare@resq.ro", "h",
                ro.upb.resq.model.enums.Rol.COORDONATOR);
        coordNou.inlocuiesteJudete(Set.of(gl));
        Utilizator coordonator = utilizatori.save(coordNou);
        Adapost adapost = adaposturi.save(new Adapost("Sala", "Str. 1", 45.44, 28.02, 500, gl));
        stocuri.save(new ro.upb.resq.model.entity.Stoc(adapost, apa, 10_000));

        // Mai multe runde, ca intercalarea celor două tranzacții să aibă loc cu adevărat.
        for (int runda = 0; runda < RUNDE; runda++) {
            Utilizator cont = utilizatori.save(new Utilizator("V" + runda, "v-conc" + runda + "@resq.ro", "h",
                    ro.upb.resq.model.enums.Rol.VOLUNTAR));
            Voluntar voluntar = voluntari.save(new Voluntar(cont, gl, "0722000000", Set.of()));
            CerereAjutor c1 = cerereNoua(gl, apa, runda * 2);
            CerereAjutor c2 = cerereNoua(gl, apa, runda * 2 + 1);

            List<Throwable> erori = confirmaSimultan(coordonator, adapost.getId(), voluntar.getId(), c1.getId(), c2.getId());

            assertThat(erori).as("runda " + runda).hasSize(1);
            assertThat(erori.get(0)).isInstanceOf(VoluntarIndisponibilException.class);
            assertThat(misiuni.countByVoluntarIdAndStatusIn(voluntar.getId(), List.of(StatusMisiune.ACTIVA))).isEqualTo(1);
        }
    }

    private CerereAjutor cerereNoua(ro.upb.resq.model.entity.Judet gl, ro.upb.resq.model.entity.Resursa apa, int i) {
        CerereAjutor cerere = new CerereAjutor("RQ-C" + (char) ('A' + i / 10) + "22" + (i % 10), "h",
                "descriere de test", "adresă", 45.43, 28.03, NivelUrgenta.MEDIU, gl);
        cerere.adaugaResursaCeruta(apa, 1);
        return cereri.save(cerere);
    }

    private List<Throwable> confirmaSimultan(Utilizator coordonator, Long adapostId, Long voluntarId,
                                             Long... cereriIds) throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(cereriIds.length);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<?>> rezultate = new ArrayList<>();
        for (Long cerereId : cereriIds) {
            rezultate.add(executor.submit(() -> {
                autentifica(coordonator);
                start.await();
                return alocare.confirma(cerereId, adapostId, voluntarId);
            }));
        }
        start.countDown();
        List<Throwable> erori = new ArrayList<>();
        for (Future<?> rezultat : rezultate) {
            try {
                rezultat.get(30, TimeUnit.SECONDS);
            } catch (ExecutionException e) {
                erori.add(e.getCause());
            }
        }
        executor.shutdown();
        return erori;
    }

    private static void autentifica(Utilizator utilizator) {
        var identitate = new UtilizatorAutentificat(utilizator.getId(), utilizator.getEmail(), utilizator.getRol());
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                identitate, null, List.of(new SimpleGrantedAuthority(identitate.autoritate()))));
    }
}
