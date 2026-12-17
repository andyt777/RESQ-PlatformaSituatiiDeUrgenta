package ro.upb.resq.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import ro.upb.resq.model.entity.EvaluareCladire;

import java.util.List;

public interface EvaluareCladireRepository extends JpaRepository<EvaluareCladire, Long> {

    @Query("SELECT e FROM EvaluareCladire e JOIN FETCH e.judet JOIN FETCH e.inginer LEFT JOIN FETCH e.adapost ORDER BY e.evaluataLa DESC")
    List<EvaluareCladire> gasesteToate();
}
