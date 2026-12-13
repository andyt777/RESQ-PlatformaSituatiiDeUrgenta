package ro.upb.resq.service;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import ro.upb.resq.ml.MlClient;
import ro.upb.resq.ml.MlHealthDto;
import ro.upb.resq.ml.ReantrenareRezultatDto;
import ro.upb.resq.model.dto.CorecturaUrgentaDto;
import ro.upb.resq.model.entity.CorecturaUrgenta;
import ro.upb.resq.model.enums.TipActiune;
import ro.upb.resq.repository.CorecturaUrgentaRepository;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static ro.upb.resq.service.AuditService.detalii;

/** Operațiile de administrare ML: metrici, corecturi și reantrenare (SPEC 8.6–8.8). */
@Service
public class MlService {

    /** Câte corecturi afișează cel mult GET /ml/corecturi (cele mai recente). */
    static final int LIMITA_LISTA_CORECTURI = 500;
    /** Câte corecturi trimitem cel mult într-o reantrenare (limita serviciului ML este 5000). */
    static final int LIMITA_LOT_REANTRENARE = 5000;

    private final MlClient mlClient;
    private final CorecturaUrgentaRepository corecturi;
    private final AuditService audit;
    private final TransactionTemplate tranzactie;

    public MlService(MlClient mlClient, CorecturaUrgentaRepository corecturi, AuditService audit,
                     PlatformTransactionManager transactionManager) {
        this.mlClient = mlClient;
        this.corecturi = corecturi;
        this.audit = audit;
        this.tranzactie = new TransactionTemplate(transactionManager);
    }

    public MlHealthDto health() {
        return mlClient.health();
    }

    public Map<String, Object> metrici() {
        Optional<Map<String, Object>> dinMl = mlClient.metrici();
        if (dinMl.isPresent()) {
            Map<String, Object> raspuns = new LinkedHashMap<>(dinMl.get());
            raspuns.put("disponibil", true);
            return raspuns;
        }
        Map<String, Object> indisponibil = new LinkedHashMap<>();
        indisponibil.put("disponibil", false);
        indisponibil.put("mesaj", "Serviciul ML nu este disponibil momentan.");
        return indisponibil;
    }

    /** Cele mai recente {@value #LIMITA_LISTA_CORECTURI} corecturi (toate sau doar cele nefolosite). */
    @Transactional(readOnly = true)
    public List<CorecturaUrgentaDto> corecturi(boolean doarNefolosite) {
        PageRequest limita = PageRequest.of(0, LIMITA_LISTA_CORECTURI);
        List<CorecturaUrgenta> lista = doarNefolosite
                ? corecturi.findNefolositeCuDetalii(limita)
                : corecturi.findToateCuDetalii(limita);
        return lista.stream().map(CorecturaUrgentaDto::din).toList();
    }

    /**
     * Trimite corecturile nefolosite la serviciul ML și le marchează ca folosite DOAR
     * dacă noul model a fost acceptat (F1 macro nu a scăzut).
     *
     * <p>Fără tranzacție în jurul apelului ML (poate dura până la 2 minute): citirea și marcarea sunt
     * tranzacții scurte, separate. Corecturile se trimit cu id-ul lor, deci o reîncercare după un eșec
     * între antrenare și marcare nu le dublează în setul serviciului ML.
     */
    public ReantrenareRezultatDto reantreneazaUrgenta() {
        // Citire: lot limitat, cele mai vechi primele; doar câmpuri simple, deci nu e nevoie de sesiune deschisă.
        List<CorecturaUrgenta> nefolosite = corecturi.findByFolositaLaAntrenareFalseOrderByIdAsc(
                PageRequest.of(0, LIMITA_LOT_REANTRENARE));
        if (nefolosite.isEmpty()) {
            return new ReantrenareRezultatDto(false, 0, 0.0, 0.0, 0,
                    "Nu există corecturi noi nefolosite pentru reantrenare.");
        }

        List<Long> ids = nefolosite.stream().map(CorecturaUrgenta::getId).toList();
        List<Map<String, Object>> payload = nefolosite.stream()
                .map(c -> {
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("id", c.getId());
                    item.put("descriere", c.getDescriere());
                    item.put("nivelCorectat", c.getNivelCorectat().name());
                    return item;
                })
                .toList();

        Optional<ReantrenareRezultatDto> raspunsOpt = mlClient.reantreneazaUrgenta(payload);
        if (raspunsOpt.isEmpty()) {
            ReantrenareRezultatDto faraMl = new ReantrenareRezultatDto(false, 0, 0.0, 0.0, nefolosite.size(),
                    "Serviciul ML nu a răspuns. Corecturile rămân păstrate pentru o reîncercare ulterioară.");
            tranzactie.executeWithoutResult(status -> auditeaza(faraMl, ids.size(), "ML_INDISPONIBIL", 0));
            return faraMl;
        }

        ReantrenareRezultatDto rezultat = raspunsOpt.get();
        tranzactie.executeWithoutResult(status -> {
            int marcate = rezultat.isAcceptat() ? corecturi.marcheazaFolosite(ids) : 0;
            auditeaza(rezultat, ids.size(), rezultat.isAcceptat() ? "ACCEPTAT" : "RESPINS", marcate);
        });
        return rezultat;
    }

    private void auditeaza(ReantrenareRezultatDto rezultat, int corecturiTrimise, String verdict, int marcate) {
        audit.inregistreaza(TipActiune.REANTRENARE_ML, "ModelUrgenta", null, detalii(
                "rezultat", verdict,
                "corecturiTrimise", corecturiTrimise,
                "corecturiMarcate", marcate,
                "acceptat", rezultat.isAcceptat(),
                "f1Vechi", rezultat.getF1Vechi(),
                "f1Nou", rezultat.getF1Nou(),
                "versiuneActiva", rezultat.getVersiuneActiva()));
    }
}
