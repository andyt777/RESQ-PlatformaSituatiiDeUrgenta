package ro.upb.resq.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ro.upb.resq.model.entity.DuplicatRespins;

import java.util.Collection;
import java.util.List;

public interface DuplicatRespinsRepository extends JpaRepository<DuplicatRespins, Long> {

    /** Perechile respinse în care AMBELE cereri fac parte din mulțimea dată. */
    @Query("select r from DuplicatRespins r where r.cerereAId in :ids and r.cerereBId in :ids")
    List<DuplicatRespins> findIntre(@Param("ids") Collection<Long> ids);
}
