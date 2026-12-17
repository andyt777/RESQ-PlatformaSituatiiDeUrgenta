package ro.upb.resq.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ro.upb.resq.model.entity.RefreshToken;

import java.util.Optional;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {

    @Query("SELECT r FROM RefreshToken r JOIN FETCH r.utilizator WHERE r.tokenHash = :hash")
    Optional<RefreshToken> findByTokenHashCuUtilizator(@Param("hash") String hash);

    @Modifying
    @Query("UPDATE RefreshToken r SET r.revocat = true WHERE r.utilizator.id = :utilizatorId AND r.revocat = false")
    int revocaToatePentruUtilizator(@Param("utilizatorId") Long utilizatorId);
}
