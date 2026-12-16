package com.pawdoku.service;

import com.pawdoku.domain.GameSession;
import com.pawdoku.domain.GameStatus;
import com.pawdoku.domain.Player;
import com.pawdoku.domain.PlayerStatistics;
import com.pawdoku.domain.UndoPawInventory;
import com.pawdoku.engine.Difficulty;
import com.pawdoku.repository.GameHistoryRepository;
import com.pawdoku.repository.GameSessionRepository;
import com.pawdoku.repository.PlayerRepository;
import com.pawdoku.repository.PlayerStatisticsRepository;
import com.pawdoku.repository.UndoPawInventoryRepository;
import com.pawdoku.web.Dtos.GameHistoryDto;
import com.pawdoku.web.Dtos.PlayerProfileDto;
import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PlayerService {
    private final PlayerRepository players;
    private final PlayerStatisticsRepository statistics;
    private final UndoPawInventoryRepository inventories;
    private final GameHistoryRepository history;
    private final GameSessionRepository sessions;
    private final Clock clock;

    public PlayerService(PlayerRepository players, PlayerStatisticsRepository statistics,
                         UndoPawInventoryRepository inventories, GameHistoryRepository history,
                         GameSessionRepository sessions, Clock clock) {
        this.players = players;
        this.statistics = statistics;
        this.inventories = inventories;
        this.history = history;
        this.sessions = sessions;
        this.clock = clock;
    }

    /** Returns the presented id if it belongs to a known player, otherwise creates a brand-new player. */
    @Transactional
    public String ensurePlayer(String presentedId) {
        if (presentedId != null && isUuid(presentedId) && players.existsById(presentedId)) return presentedId;
        String id = UUID.randomUUID().toString();
        players.save(new Player(id, clock.instant()));
        statistics.save(new PlayerStatistics(id));
        inventories.save(new UndoPawInventory(id));
        return id;
    }

    @Transactional(readOnly = true)
    public PlayerProfileDto profile(String playerId) {
        PlayerStatistics s = statistics.findByPlayerId(playerId).orElseThrow();
        UndoPawInventory inv = inventories.findByPlayerId(playerId).orElseThrow();
        Map<String, Long> best = new LinkedHashMap<>();
        for (Difficulty d : Difficulty.values()) best.put(d.name(), s.bestTime(d));
        String active = sessions.findByPlayerIdAndStatus(playerId, GameStatus.IN_PROGRESS).stream()
                .findFirst().map(GameSession::getId).orElse(null);
        double winRate = s.getGamesPlayed() == 0 ? 0 : (double) s.getGamesWon() / s.getGamesPlayed();
        return new PlayerProfileDto(playerId, s.getTotalStars(), inv.getBalance(), inv.getTotalEarned(),
                inv.getTotalUsed(), s.getGamesPlayed(), s.getGamesWon(), s.getGamesLost(), s.getGamesAbandoned(),
                s.getThreeStarWins(), winRate, s.getTotalPlayTimeMs(), best, active);
    }

    @Transactional(readOnly = true)
    public List<GameHistoryDto> history(String playerId, int limit) {
        return history.findByPlayerIdOrderByFinishedAtDesc(playerId, PageRequest.of(0, limit)).stream()
                .map(h -> new GameHistoryDto(h.getGameId(), h.getDifficulty().name(), h.getResult().name(),
                        h.getStars(), h.getElapsedMs(), h.getCatsPlaced(), h.getMistakes(),
                        h.isUndoPawAwarded(), h.getFinishedAt().toString()))
                .toList();
    }

    private static boolean isUuid(String s) {
        try {
            UUID.fromString(s);
            return true;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }
}
