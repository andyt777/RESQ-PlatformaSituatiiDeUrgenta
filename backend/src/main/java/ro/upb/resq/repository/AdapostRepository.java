package ro.upb.resq.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ro.upb.resq.model.entity.Adapost;

import java.util.List;

public interface AdapostRepository extends JpaRepository<Adapost, Long> {

    List<Adapost> findByJudetId(Long judetId);

    /** Toate adăposturile, cu județul încărcat în aceeași interogare. */
    @Query("select a from Adapost a join fetch a.judet j order by j.cod, a.nume")
    List<Adapost> findToateCuJudet();

    @Query("select a from Adapost a join fetch a.judet j where j.cod = :judetCod order by a.nume")
    List<Adapost> findDinJudet(@Param("judetCod") String judetCod);
}
