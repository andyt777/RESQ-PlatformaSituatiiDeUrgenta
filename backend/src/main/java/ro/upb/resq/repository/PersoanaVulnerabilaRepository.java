package ro.upb.resq.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import ro.upb.resq.model.entity.PersoanaVulnerabila;

import java.util.List;

public interface PersoanaVulnerabilaRepository extends JpaRepository<PersoanaVulnerabila, Long> {

    @Query("SELECT p FROM PersoanaVulnerabila p JOIN FETCH p.judet ORDER BY p.contactata ASC, p.dataConsimtamant DESC")
    List<PersoanaVulnerabila> gasesteToate();
}
