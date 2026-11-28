package ro.upb.resq.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import ro.upb.resq.model.entity.JurnalAudit;
import ro.upb.resq.model.enums.TipActiune;
import ro.upb.resq.repository.JurnalAuditRepository;
import ro.upb.resq.security.UtilizatorCurent;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Jurnalul de audit (SPEC 6.14). Se apelează din service-uri, în ACEEAȘI tranzacție cu
 * acțiunea (MANDATORY): dacă acțiunea se anulează, dispare și intrarea din jurnal, și invers.
 */
@Service
public class AuditService {

    /** Lungimea coloanei „detalii”. */
    static final int LUNGIME_MAXIMA_DETALII = 4000;

    private final JurnalAuditRepository jurnal;
    private final UtilizatorCurent utilizatorCurent;
    private final ObjectMapper json;

    public AuditService(JurnalAuditRepository jurnal, UtilizatorCurent utilizatorCurent, ObjectMapper json) {
        this.jurnal = jurnal;
        this.utilizatorCurent = utilizatorCurent;
        this.json = json;
    }

    /** Utilizatorul se ia din contextul de securitate; null pentru acțiuni de sistem. */
    @Transactional(propagation = Propagation.MANDATORY)
    public JurnalAudit inregistreaza(TipActiune actiune, String entitate, Long entitateId, Map<String, ?> detalii) {
        return jurnal.save(new JurnalAudit(actiune, entitate, entitateId, serializeaza(detalii),
                utilizatorCurent.obtineOptional().orElse(null)));
    }

    /**
     * Construiește detaliile din perechi cheie-valoare, păstrând ordinea și acceptând null
     * (Map.of nu acceptă null). Ex.: detalii("inainte", 10, "dupa", 7).
     */
    public static Map<String, Object> detalii(Object... perechi) {
        if (perechi.length % 2 != 0) {
            throw new IllegalArgumentException("Detaliile se dau în perechi cheie-valoare.");
        }
        Map<String, Object> rezultat = new LinkedHashMap<>();
        for (int i = 0; i < perechi.length; i += 2) {
            rezultat.put(String.valueOf(perechi[i]), perechi[i + 1]);
        }
        return rezultat;
    }

    private String serializeaza(Map<String, ?> detalii) {
        try {
            String text = json.writeValueAsString(detalii);
            // Un JSON tăiat nu mai e valid, așa că marcăm explicit trunchierea.
            return text.length() <= LUNGIME_MAXIMA_DETALII ? text : "{\"trunchiat\":true}";
        } catch (JsonProcessingException e) {
            return "{\"eroareSerializare\":true}";
        }
    }
}
