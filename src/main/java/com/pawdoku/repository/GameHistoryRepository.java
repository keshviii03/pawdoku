package com.pawdoku.repository;

import com.pawdoku.domain.GameHistory;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface GameHistoryRepository extends JpaRepository<GameHistory, Long> {
    List<GameHistory> findByPlayerIdOrderByFinishedAtDesc(String playerId, Pageable pageable);
}
