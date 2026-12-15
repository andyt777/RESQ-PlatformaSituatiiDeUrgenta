package ro.upb.resq.service;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.TestPropertySource;
import ro.upb.resq.security.UtilizatorAutentificat;
import ro.upb.resq.exception.StocInsuficientException;
import ro.upb.resq.model.dto.MiscareStocRequest;
import ro.upb.resq.model.entity.Adapost;
import ro.upb.resq.model.entity.Stoc;
import ro.upb.resq.model.entity.Utilizator;
import ro.upb.resq.model.enums.Rol;
import ro.upb.resq.model.enums.TipMiscare;
import ro.upb.resq.repository.AdapostRepository;
import ro.upb.resq.repository.JudetRepository;
import ro.upb.resq.repository.MiscareStocRepository;
import ro.upb.resq.repository.ResursaRepository;
import ro.upb.resq.repository.StocRepository;
import ro.upb.resq.repository.UtilizatorRepository;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Testează blocarea pesimistă pe baza reală (H2): 10 ieșiri simultane de câte 1 dintr-un
 * stoc de 10 trebuie să-l aducă exact la 0, fără actualizări pierdute.
 * Metoda NU este @Transactional: fiecare fir are tranzacția lui, ca în producție.
 */
@SpringBootTest
@ActiveProfiles("test")
@TestPropertySource(properties = "spring.datasource.url=jdbc:h2:mem:resq_concurenta;MODE=PostgreSQL;"
        + "DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1;LOCK_TIMEOUT=10000")
class StocConcurentaTest {

    private static final int FIRE = 10;

    @Autowired private StocService stocService;
    @Autowired private StocRepository stocuri;
    @Autowired private MiscareStocRepository miscari;
    @Autowired private AdapostRepository adaposturi;
    @Autowired private JudetRepository judete;
    @Autowired private ResursaRepository resurse;
    @Autowired private UtilizatorRepository utilizatori;

    @Test
    void iesiriSimultaneNuPierdActualizari() throws Exception {
        var gl = judete.findByCod("GL").orElseThrow();
        Utilizator coordNou = new Utilizator("Coord", "coord-concurenta@resq.ro", "hash", Rol.COORDONATOR);
        coordNou.inlocuiesteJudete(Set.of(gl));
        Utilizator coordonator = utilizatori.save(coordNou);
        Adapost adapost = adaposturi.save(new Adapost("Sala", "Str. 1", 45.4, 28.0, 100, gl));
        Stoc stoc = stocuri.save(new Stoc(adapost, resurse.findAll().get(0), FIRE));

        ExecutorService executor = Executors.newFixedThreadPool(FIRE);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<?>> rezultate = new ArrayList<>();
        for (int i = 0; i < FIRE; i++) {
            rezultate.add(executor.submit(() -> {
                autentifica(coordonator); // contextul de securitate e per fir
                start.await(); // toate firele pornesc în același moment
                return stocService.inregistreazaMiscare(stoc.getId(), new MiscareStocRequest(TipMiscare.IESIRE, 1));
            }));
        }
        start.countDown();
        for (Future<?> rezultat : rezultate) {
            rezultat.get(30, TimeUnit.SECONDS); // aruncă dacă vreun fir a eșuat
        }
        executor.shutdown();
        autentifica(coordonator);

        assertThat(stocuri.findById(stoc.getId()).orElseThrow().getCantitate()).isZero();
        assertThat(miscari.findIstoric(stoc.getId())).hasSize(FIRE);
        assertThatThrownBy(() -> stocService.inregistreazaMiscare(stoc.getId(),
                new MiscareStocRequest(TipMiscare.IESIRE, 1)))
                .isInstanceOf(StocInsuficientException.class);
        SecurityContextHolder.clearContext();
    }

    private static void autentifica(Utilizator utilizator) {
        var identitate = new UtilizatorAutentificat(utilizator.getId(), utilizator.getEmail(), utilizator.getRol());
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                identitate, null, List.of(new SimpleGrantedAuthority(identitate.autoritate()))));
    }
}
