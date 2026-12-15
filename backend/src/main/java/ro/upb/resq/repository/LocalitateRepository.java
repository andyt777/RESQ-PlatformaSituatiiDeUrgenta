package ro.upb.resq.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ro.upb.resq.model.entity.Localitate;

import java.util.List;

public interface LocalitateRepository extends JpaRepository<Localitate, Long> {

    List<Localitate> findByJudetCodOrderByNumeAsc(String judetCod);
}
