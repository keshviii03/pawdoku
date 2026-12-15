package com.pawdoku.repository;

import com.pawdoku.domain.UndoPawInventory;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UndoPawInventoryRepository extends JpaRepository<UndoPawInventory, Long> {
    Optional<UndoPawInventory> findByPlayerId(String playerId);
}
