package ro.upb.resq.service;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ro.upb.resq.model.dto.JurnalAuditDto;
import ro.upb.resq.model.dto.PaginaDto;
import ro.upb.resq.model.entity.JurnalAudit;
import ro.upb.resq.model.enums.TipActiune;
import ro.upb.resq.repository.JurnalAuditRepository;

import java.time.LocalDate;

/** Citirea jurnalului de audit, filtrată și paginată. Doar citire: jurnalul nu se modifică. */
@Service
public class JurnalAuditService {

    public static final int DIMENSIUNE_MAXIMA_PAGINA = 100;

    private final JurnalAuditRepository jurnal;

    public JurnalAuditService(JurnalAuditRepository jurnal) {
        this.jurnal = jurnal;
    }

    @Transactional(readOnly = true)
    public PaginaDto<JurnalAuditDto> cauta(Long utilizatorId, TipActiune actiune, LocalDate de, LocalDate pana,
                                           int pagina, int dimensiune) {
        Specification<JurnalAudit> filtre = Specification.<JurnalAudit>unrestricted()
                .and(dupaUtilizator(utilizatorId))
                .and(dupaActiune(actiune))
                .and(dinData(de))
                .and(panaLaData(pana));
        PageRequest cerere = PageRequest.of(Math.max(pagina, 0),
                Math.clamp(dimensiune, 1, DIMENSIUNE_MAXIMA_PAGINA),
                Sort.by(Sort.Direction.DESC, "data", "id"));
        return PaginaDto.din(jurnal.findAll(filtre, cerere), JurnalAuditDto::din);
    }

    private static Specification<JurnalAudit> dupaUtilizator(Long id) {
        return (intrare, q, cb) -> id == null ? null : cb.equal(intrare.get("utilizator").get("id"), id);
    }

    private static Specification<JurnalAudit> dupaActiune(TipActiune actiune) {
        return (intrare, q, cb) -> actiune == null ? null : cb.equal(intrare.get("actiune"), actiune);
    }

    private static Specification<JurnalAudit> dinData(LocalDate de) {
        return (intrare, q, cb) -> de == null ? null : cb.greaterThanOrEqualTo(intrare.get("data"), de.atStartOfDay());
    }

    /** „Până la” include toată ziua respectivă. */
    private static Specification<JurnalAudit> panaLaData(LocalDate pana) {
        return (intrare, q, cb) -> pana == null ? null
                : cb.lessThan(intrare.get("data"), pana.plusDays(1).atStartOfDay());
    }
}
