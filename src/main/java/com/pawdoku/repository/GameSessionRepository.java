package com.pawdoku.repository;

import com.pawdoku.domain.GameSession;
import com.pawdoku.domain.GameStatus;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface GameSessionRepository extends JpaRepository<GameSession, String> {

    /** Row-locks the game so concurrent requests (double clicks, two tabs) are applied one at a time. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select g from GameSession g where g.id = :id and g.playerId = :playerId")
    Optional<GameSession> findForUpdate(@Param("id") String id, @Param("playerId") String playerId);

    Optional<GameSession> findByIdAndPlayerId(String id, String playerId);

    List<GameSession> findByPlayerIdAndStatus(String playerId, GameStatus status);

    boolean existsByIdAndPlayerId(String id, String playerId);
}
