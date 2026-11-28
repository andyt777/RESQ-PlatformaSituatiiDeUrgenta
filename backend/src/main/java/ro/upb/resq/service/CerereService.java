package ro.upb.resq.service;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ro.upb.resq.exception.ResursaInexistentaException;
import ro.upb.resq.model.dto.CerereCreataDto;
import ro.upb.resq.model.dto.CerereRequest;
import ro.upb.resq.model.dto.ResursaCerutaRequest;
import ro.upb.resq.model.dto.StatusCerereDto;
import ro.upb.resq.model.entity.CerereAjutor;
import ro.upb.resq.model.entity.Judet;
import ro.upb.resq.model.entity.Resursa;
import ro.upb.resq.repository.CerereAjutorRepository;
import ro.upb.resq.repository.JudetRepository;
import ro.upb.resq.repository.ResursaRepository;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class CerereService {

    /** Câte încercări de a genera un cod de urmărire unic înainte de a renunța. */
    private static final int INCERCARI_COD_UNIC = 10;

    private final CerereAjutorRepository cereri;
    private final JudetRepository judete;
    private final ResursaRepository resurse;
    private final GeneratorCoduri generator;
    private final PasswordEncoder encoder;

    public CerereService(CerereAjutorRepository cereri, JudetRepository judete, ResursaRepository resurse,
                         GeneratorCoduri generator, PasswordEncoder encoder) {
        this.cereri = cereri;
        this.judete = judete;
        this.resurse = resurse;
        this.generator = generator;
        this.encoder = encoder;
    }

    /**
     * Salvează cererea cetățeanului și întoarce cele două coduri. Codul de confirmare
     * se păstrează doar criptat, deci acesta este singurul moment în care se vede în clar.
     */
    @Transactional
    public CerereCreataDto creeaza(CerereRequest formular) {
        Judet judet = judete.findByCod(formular.getJudetCod().trim().toUpperCase())
                .orElseThrow(() -> new ResursaInexistentaException("Județ", formular.getJudetCod()));
        String codConfirmare = generator.codConfirmare();

        CerereAjutor cerere = new CerereAjutor(codUrmarireUnic(), encoder.encode(codConfirmare),
                formular.getDescriere().trim(), formular.getAdresa().trim(),
                formular.getLatitudine(), formular.getLongitudine(), formular.getNrPersoane(),
                formular.isAreVulnerabili(), formular.isAreRaniti(), formular.getNivelUrgenta(), judet);
        cumuleazaResurse(formular.getResurse()).forEach((resursaId, cantitate) ->
                cerere.adaugaResursaCeruta(resursa(resursaId), cantitate));

        // Apelurile către ML (urgență, timp estimat, duplicate) se adaugă în Etapa 5.
        CerereAjutor salvata = cereri.save(cerere);
        return new CerereCreataDto(salvata.getCodUrmarire(), codConfirmare, salvata.getTimpEstimatMinute());
    }

    @Transactional(readOnly = true)
    public StatusCerereDto statusDupaCod(String codUrmarire) {
        String cod = codUrmarire.trim().toUpperCase();
        return cereri.findByCodUrmarire(cod)
                .map(StatusCerereDto::din)
                .orElseThrow(() -> new ResursaInexistentaException("Cerere", cod));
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
