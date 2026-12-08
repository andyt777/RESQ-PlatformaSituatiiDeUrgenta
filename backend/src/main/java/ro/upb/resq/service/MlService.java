package ro.upb.resq.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ro.upb.resq.ml.MlClient;
import ro.upb.resq.ml.MlHealthDto;
import ro.upb.resq.ml.ReantrenareRezultatDto;
import ro.upb.resq.model.dto.CorecturaUrgentaDto;
import ro.upb.resq.model.entity.CorecturaUrgenta;
import ro.upb.resq.repository.CorecturaUrgentaRepository;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Operațiile de administrare ML: metrici, corecturi și reantrenare (SPEC 8.6–8.8). */
@Service
public class MlService {

    private final MlClient mlClient;
    private final CorecturaUrgentaRepository corecturi;

    public MlService(MlClient mlClient, CorecturaUrgentaRepository corecturi) {
        this.mlClient = mlClient;
        this.corecturi = corecturi;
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

    @Transactional(readOnly = true)
    public List<CorecturaUrgentaDto> corecturi(boolean doarNefolosite) {
        List<CorecturaUrgenta> lista = doarNefolosite
                ? corecturi.findNefolositeCuDetalii()
                : corecturi.findToateCuDetalii();
        return lista.stream().map(CorecturaUrgentaDto::din).toList();
    }

    /**
     * Trimite corecturile nefolosite la serviciul ML și le marchează ca folosite DOAR
     * dacă noul model a fost acceptat (F1 macro nu a scăzut).
     */
    @Transactional
    public ReantrenareRezultatDto reantreneazaUrgenta() {
        List<CorecturaUrgenta> nefolosite = corecturi.findByFolositaLaAntrenareFalse();
        if (nefolosite.isEmpty()) {
            return new ReantrenareRezultatDto(false, 0, 0.0, 0.0, 0,
                    "Nu există corecturi noi nefolosite pentru reantrenare.");
        }

        List<Map<String, Object>> payload = nefolosite.stream()
                .map(c -> Map.<String, Object>of(
                        "descriere", c.getDescriere(),
                        "nivelCorectat", c.getNivelCorectat().name()))
                .toList();

        Optional<ReantrenareRezultatDto> raspunsOpt = mlClient.reantreneazaUrgenta(payload);
        if (raspunsOpt.isEmpty()) {
            return new ReantrenareRezultatDto(false, 0, 0.0, 0.0, nefolosite.size(),
                    "Serviciul ML nu a răspuns. Corecturile rămân păstrate pentru o reîncercare ulterioară.");
        }

        ReantrenareRezultatDto rezultat = raspunsOpt.get();
        if (rezultat.isAcceptat()) {
            nefolosite.forEach(CorecturaUrgenta::marcheazaFolositaLaAntrenare);
        }
        return rezultat;
    }
}
