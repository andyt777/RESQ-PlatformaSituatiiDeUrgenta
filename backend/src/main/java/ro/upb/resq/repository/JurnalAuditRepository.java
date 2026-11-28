package ro.upb.resq.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ro.upb.resq.model.entity.JurnalAudit;

public interface JurnalAuditRepository extends JpaRepository<JurnalAudit, Long> {
}
