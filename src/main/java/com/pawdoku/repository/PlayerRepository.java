package com.pawdoku.repository;

import com.pawdoku.domain.Player;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PlayerRepository extends JpaRepository<Player, String> { }
