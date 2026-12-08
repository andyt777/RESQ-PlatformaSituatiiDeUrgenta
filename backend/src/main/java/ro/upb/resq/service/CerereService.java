package ro.upb.resq.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ro.upb.resq.exception.CaptchaInvalidException;
import ro.upb.resq.exception.ResursaInexistentaException;
import ro.upb.resq.exception.TranzitieInvalidaException;
import ro.upb.resq.ml.MlClient;
import ro.upb.resq.model.dto.CerereCoadaDto;
import ro.upb.resq.model.dto.CerereCreataDto;
import ro.upb.resq.model.dto.CerereRequest;
import ro.upb.resq.model.dto.ResursaCerutaRequest;
import ro.upb.resq.model.dto.StatusCerereDto;
import ro.upb.resq.model.entity.CerereAjutor;
import ro.upb.resq.model.entity.CorecturaUrgenta;
import ro.upb.resq.model.entity.Judet;
import ro.upb.resq.model.entity.Resursa;
import ro.upb.resq.model.enums.NivelUrgenta;
import ro.upb.resq.model.enums.StatusCerere;
import ro.upb.resq.model.enums.TipActiune;
import ro.upb.resq.repository.CerereAjutorRepository;
import ro.upb.resq.repository.CorecturaUrgentaRepository;
import ro.upb.resq.repository.JudetRepository;
import ro.upb.resq.repository.ResursaRepository;
import ro.upb.resq.repository.VoluntarRepository;
import ro.upb.resq.security.UtilizatorCurent;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static ro.upb.resq.service.AuditService.detalii;

@Service
public class CerereService {

    /** Câte încercări de a genera un cod de urmărire unic înainte de a renunța. */
    private static final int INCERCARI_COD_UNIC = 10;
    private static final List<StatusCerere> STATUSURI_ACTIVE = List.of(
            StatusCerere.NOUA, StatusCerere.ALOCATA, StatusCerere.IN_LIVRARE);
    /** Roboții prinși de câmpul capcană primesc același mesaj ca la un captcha greșit. */
    static final String MESAJ_RESPINS = CaptchaService.MESAJ_ESEC;

    private static final Logger log = LoggerFactory.getLogger(CerereService.class);

    private final CerereAjutorRepository cereri;
    private final JudetRepository judete;
    private final ResursaRepository resurse;
    private final CorecturaUrgentaRepository corecturi;
    private final VoluntarRepository voluntari;
    private final GeneratorCoduri generator;
    private final PasswordEncoder encoder;
    private final CaptchaService captcha;
    private final PrioritateService prioritate;
    private final AuditService audit;
    private final UtilizatorCurent utilizatorCurent;
    private final MlClient mlClient;
    private final DuplicatService duplicatService;
    private final Clock clock;

    public CerereService(CerereAjutorRepository cereri, JudetRepository judete, ResursaRepository resurse,
                         CorecturaUrgentaRepository corecturi, VoluntarRepository voluntari,
                         GeneratorCoduri generator, PasswordEncoder encoder, CaptchaService captcha,
                         PrioritateService prioritate, AuditService audit, UtilizatorCurent utilizatorCurent,
                         MlClient mlClient, DuplicatService duplicatService, Clock clock) {
        this.cereri = cereri;
        this.judete = judete;
        this.resurse = resurse;
        this.corecturi = corecturi;
        this.voluntari = voluntari;
        this.generator = generator;
        this.encoder = encoder;
        this.captcha = captcha;
        this.prioritate = prioritate;
        this.audit = audit;
        this.utilizatorCurent = utilizatorCurent;
        this.mlClient = mlClient;
        this.duplicatService = duplicatService;
        this.clock = clock;
    }

    /**
     * Salvează cererea cetățeanului și întoarce cele două coduri. Codul de confirmare
     * se păstrează doar criptat, deci acesta este singurul moment în care se vede în clar.
     */
    @Transactional
    public CerereCreataDto creeaza(CerereRequest formular) {
        verificaAntiAbuz(formular);
        Judet judet = judete.findByCod(formular.getJudetCod().trim().toUpperCase())
                .orElseThrow(() -> new ResursaInexistentaException("Județ", formular.getJudetCod()));
        String codConfirmare = generator.codConfirmare();

        CerereAjutor cerere = new CerereAjutor(codUrmarireUnic(), encoder.encode(codConfirmare),
                formular.getDescriere().trim(), formular.getAdresa().trim(),
                formular.getLatitudine(), formular.getLongitudine(), formular.getNrPersoane(),
                formular.isAreVulnerabili(), formular.isAreRaniti(), formular.getNivelUrgenta(), judet);
        cumuleazaResurse(formular.getResurse()).forEach((resursaId, cantitate) ->
                cerere.adaugaResursaCeruta(resursa(resursaId), cantitate));

        imbogatesteCuMl(cerere, judet);
        CerereAjutor salvata = cereri.save(cerere);
        detecteazaDuplicateFaraSaBlocheze(judet.getId());
        return new CerereCreataDto(salvata.getCodUrmarire(), codConfirmare, salvata.getTimpEstimatMinute());
    }

    /**
     * Apelează ML pentru urgență din text și timp estimat; dacă ML e oprit sau aruncă excepție,
     * câmpurile *Ml rămân null și cererea se salvează normal (SPEC 8.8).
     */
    private void imbogatesteCuMl(CerereAjutor cerere, Judet judet) {
        if (mlClient == null) {
            return;
        }
        try {
            mlClient.clasificaUrgenta(cerere.getDescriere()).ifPresent(p -> {
                cerere.setNivelSugeratMl(p.getNivelSugerat());
                cerere.setIncrederePrognozaMl(p.getIncredere());
                String cuvinte = String.join(", ", p.getCuvinteCheie());
                cerere.setCuvinteCheieMl(cuvinte.length() > 500 ? cuvinte.substring(0, 500) : cuvinte);
            });
        } catch (RuntimeException ex) {
            log.warn("Clasificarea ML a urgenței a eșuat; cererea continuă fără sugestie: {}", ex.getMessage());
        }

        try {
            int ora = LocalDateTime.now(clock).getHour();
            long activeJudet = cereri.countByJudetIdAndStatusIn(judet.getId(), STATUSURI_ACTIVE);
            long voluntariDisp = voluntari.countByJudetIdAndDisponibilTrue(judet.getId());
            mlClient.estimeazaTimp(cerere.getNivelUrgenta(), judet.getCod(), cerere.getNrPersoane(),
                    cerere.isAreRaniti(), ora, activeJudet, voluntariDisp)
                    .ifPresent(t -> cerere.setTimpEstimatMinute(t.getMinuteEstimate()));
        } catch (RuntimeException ex) {
            log.warn("Estimarea ML a timpului de rezolvare a eșuat: {}", ex.getMessage());
        }
    }

    private void detecteazaDuplicateFaraSaBlocheze(Long judetId) {
        if (duplicatService == null) {
            return;
        }
        try {
            duplicatService.detecteazaPentruJudet(judetId);
        } catch (RuntimeException ex) {
            log.warn("Detectarea ML a duplicatelor a eșuat: {}", ex.getMessage());
        }
    }

    /**
     * Întâi captcha-ul (care se consumă oricum), apoi câmpul capcană. Câmpul capcană completat dă
     * exact același răspuns ca un captcha greșit, ca robotul să nu afle ce l-a dat de gol.
     */
    private void verificaAntiAbuz(CerereRequest formular) {
        captcha.verifica(formular.getCaptchaId(), formular.getCaptchaRaspuns());
        if (formular.getWebsite() != null && !formular.getWebsite().isBlank()) {
            log.info("Cerere respinsă: câmpul capcană a fost completat.");
            throw new CaptchaInvalidException(MESAJ_RESPINS);
        }
    }

    @Transactional(readOnly = true)
    public StatusCerereDto statusDupaCod(String codUrmarire) {
        String cod = codUrmarire.trim().toUpperCase();
        return cereri.findByCodUrmarire(cod)
                .map(StatusCerereDto::din)
                .orElseThrow(() -> new ResursaInexistentaException("Cerere", cod));
    }

    /**
     * Coordonatorul schimbă nivelul. Sugestia ML NU schimbă singură scorul (6.4); dar când
     * coordonatorul alege alt nivel decât cel sugerat, alegerea lui devine un exemplu etichetat (8.6).
     */
    @Transactional
    public CerereCoadaDto schimbaNivel(Long cerereId, NivelUrgenta nivelNou) {
        // Cu blocare: altfel, o alocare confirmată între timp ar fi suprascrisă cu statusul vechi (NOUA).
        CerereAjutor cerere = cereri.findByIdPentruActualizare(cerereId)
                .orElseThrow(() -> new ResursaInexistentaException("Cerere", cerereId));
        if (!cerere.getStatus().esteActiva()) {
            throw new TranzitieInvalidaException("Nivelul se poate schimba doar la o cerere activă.");
        }
        NivelUrgenta inainte = cerere.getNivelUrgenta();
        cerere.setNivelUrgenta(nivelNou);

        boolean corectura = nivelNou != cerere.getNivelSugeratMl();
        if (corectura) {
            corecturi.save(new CorecturaUrgenta(cerere, cerere.getNivelSugeratMl(), nivelNou, utilizatorCurent.obtine()));
        }
        audit.inregistreaza(TipActiune.SCHIMBARE_NIVEL, "CerereAjutor", cerere.getId(), detalii(
                "inainte", inainte, "dupa", nivelNou, "sugestieMl", cerere.getNivelSugeratMl(),
                "corecturaSalvata", corectura));

        LocalDateTime acum = LocalDateTime.now(clock);
        return CerereCoadaDto.din(cerere, prioritate.scor(cerere, acum), prioritate.minuteAsteptare(cerere, acum));
    }

    /**
     * Dacă aceeași resursă apare de mai multe ori în formular, cantitățile se adună.
     * LinkedHashMap păstrează ordinea în care au fost alese resursele.
     */
    static Map<Long, Integer> cumuleazaResurse(List<ResursaCerutaRequest> cerute) {
        Map<Long, Integer> cantitati = new LinkedHashMap<>();
        for (ResursaCerutaRequest rc : cerute) {
            cantitati.merge(rc.getResursaId(), rc.getCantitate(), Integer::sum);
        }
        return cantitati;
    }

    private String codUrmarireUnic() {
        for (int i = 0; i < INCERCARI_COD_UNIC; i++) {
            String cod = generator.codUrmarire();
            if (!cereri.existsByCodUrmarire(cod)) {
                return cod;
            }
        }
        throw new IllegalStateException("Nu s-a putut genera un cod de urmărire unic.");
    }

    private Resursa resursa(Long id) {
        return resurse.findById(id).orElseThrow(() -> new ResursaInexistentaException("Resursă", id));
    }
}
