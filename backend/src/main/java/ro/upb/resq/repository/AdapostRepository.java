package ro.upb.resq.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ro.upb.resq.model.entity.Adapost;

import java.util.List;

public interface AdapostRepository extends JpaRepository<Adapost, Long> {

    List<Adapost> findByJudetId(Long judetId);
}
