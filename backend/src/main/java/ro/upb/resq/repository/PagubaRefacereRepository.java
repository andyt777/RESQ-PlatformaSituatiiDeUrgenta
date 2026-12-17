package ro.upb.resq.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import ro.upb.resq.model.entity.PagubaRefacere;

import java.util.List;

public interface PagubaRefacereRepository extends JpaRepository<PagubaRefacere, Long> {

    @Query("SELECT p FROM PagubaRefacere p JOIN FETCH p.incident JOIN FETCH p.judet JOIN FETCH p.raportatDe ORDER BY p.creatLa DESC")
    List<PagubaRefacere> gasesteToate();
}
