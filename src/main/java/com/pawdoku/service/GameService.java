package com.pawdoku.service;

import com.pawdoku.domain.GameHistory;
import com.pawdoku.domain.GameSession;
import com.pawdoku.domain.GameStatus;
import com.pawdoku.domain.PlayerStatistics;
import com.pawdoku.domain.UndoPawInventory;
import com.pawdoku.engine.BoardGenerator;
import com.pawdoku.engine.Cell;
import com.pawdoku.engine.CellCodec;
import com.pawdoku.engine.Difficulty;
import com.pawdoku.engine.PlacementRules;
import com.pawdoku.engine.PlacementRules.Violation;
import com.pawdoku.engine.Puzzle;
import com.pawdoku.repository.GameHistoryRepository;
import com.pawdoku.repository.GameSessionRepository;
import com.pawdoku.repository.PlayerStatisticsRepository;
import com.pawdoku.repository.UndoPawInventoryRepository;
import com.pawdoku.web.Dtos.CellDto;
import com.pawdoku.web.Dtos.GameEvent;
import com.pawdoku.web.Dtos.GameStateDto;
import com.pawdoku.web.Dtos.PlaceCatResponse;
import com.pawdoku.web.Dtos.UndoResponse;
import com.pawdoku.web.GameException;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * All gameplay rules live here. Every mutating call row-locks the game, so a refresh, a double
 * click or a second tab can never apply a move, an undo or a reward twice.
 */
@Service
public class GameService {
    private final GameSessionRepository sessions;
    private final PlayerStatisticsRepository statistics;
    private final UndoPawInventoryRepository inventories;
    private final GameHistoryRepository history;
    private final BoardGenerator generator;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    public GameService(GameSessionRepository sessions, PlayerStatisticsRepository statistics,
                       UndoPawInventoryRepository inventories, GameHistoryRepository history,
                       BoardGenerator generator, ApplicationEventPublisher events, Clock clock) {
        this.sessions = sessions;
        this.statistics = statistics;
        this.inventories = inventories;
        this.history = history;
        this.generator = generator;
        this.events = events;
        this.clock = clock;
    }

    // ---------------------------------------------------------------- queries

    @Transactional(readOnly = true)
    public GameStateDto state(String gameId, String playerId) {
        GameSession g = sessions.findByIdAndPlayerId(gameId, playerId).orElseThrow(GameService::notFound);
        return toState(g, clock.instant());
    }

    @Transactional(readOnly = true)
    public Optional<GameStateDto> active(String playerId) {
        return sessions.findByPlayerIdAndStatus(playerId, GameStatus.IN_PROGRESS).stream().findFirst()
                .map(g -> toState(g, clock.instant()));
    }

    @Transactional(readOnly = true)
    public boolean owns(String gameId, String playerId) {
        return sessions.existsByIdAndPlayerId(gameId, playerId);
    }

    // ---------------------------------------------------------------- commands

    @Transactional
    public GameStateDto start(String playerId, Difficulty difficulty) {
        Instant now = clock.instant();
        // A player has one live game at a time; starting a new one abandons the old one.
        for (GameSession old : sessions.findByPlayerIdAndStatus(playerId, GameStatus.IN_PROGRESS)) {
            GameSession locked = sessions.findForUpdate(old.getId(), playerId).orElseThrow();
            if (locked.isInProgress()) {
                finish(locked, GameStatus.ABANDONED, now);
                publish("ABANDONED", locked, now);
            }
        }
        Puzzle puzzle = generator.generate(difficulty.size());
        GameSession g = new GameSession(UUID.randomUUID().toString(), playerId, difficulty,
                CellCodec.encodeGrid(puzzle.regions()), CellCodec.encodeInts(puzzle.solution()), now);
        sessions.save(g);
        return toState(g, now);
    }

    @Transactional
    public PlaceCatResponse placeCat(String gameId, String playerId, int row, int col) {
        GameSession g = lock(gameId, playerId);
        requireActive(g);
        int n = g.getDifficulty().size();
        if (row < 0 || row >= n || col < 0 || col >= n) {
            throw new GameException(HttpStatus.BAD_REQUEST, "OUT_OF_BOUNDS",
                    "That cell is outside the " + n + "×" + n + " board.");
        }
        Instant now = clock.instant();
        Cell cell = new Cell(row, col);
        List<Cell> cats = g.cats();
        List<Cell> wrong = g.wrongCells();
        if (cats.contains(cell)) {
            throw new GameException(HttpStatus.CONFLICT, "ALREADY_OCCUPIED", "There's already a cat on that tile.");
        }
        if (wrong.contains(cell)) {
            throw new GameException(HttpStatus.CONFLICT, "ALREADY_TRIED",
                    "You already tried that tile. Use an Undo Paw to take the mistake back.");
        }

        boolean correct = g.solution()[row] == col;
        Violation violation = PlacementRules.check(g.regions(), cats, row, col);
        String outcome;
        String message;
        if (correct) {
            cats.add(cell);
            g.setCats(cats);
            if (cats.size() == n) {
                finish(g, GameStatus.WON, now);
                outcome = "WON";
                message = "Every cat found a home!";
            } else {
                outcome = "CORRECT";
                message = "Purr-fect! Cat placed (" + cats.size() + " of " + n + ").";
            }
        } else {
            g.loseHeart();
            wrong.add(cell);
            g.setWrongCells(wrong);
            if (g.getHearts() <= 0) {
                finish(g, GameStatus.LOST, now);
                outcome = "LOST";
                message = "Out of hearts. The cats scattered!";
            } else {
                outcome = "WRONG";
                message = wrongMessage(violation) + " You lost a heart.";
            }
        }
        g.touch();
        GameStateDto state = toState(g, now);
        publish(outcome, state);
        return new PlaceCatResponse(outcome, correct, correct ? "NONE" : violation.name(), message,
                new CellDto(row, col), state);
    }

    @Transactional
    public UndoResponse undo(String gameId, String playerId) {
        GameSession g = lock(gameId, playerId);
        requireActive(g);
        List<Cell> wrong = g.wrongCells();
        if (wrong.isEmpty()) {
            throw new GameException(HttpStatus.CONFLICT, "NOTHING_TO_UNDO", "There's no mistake to undo.");
        }
        UndoPawInventory inventory = inventories.findByPlayerId(playerId).orElseThrow();
        if (!inventory.consume()) {
            throw new GameException(HttpStatus.CONFLICT, "NO_UNDO_PAWS",
                    "You're out of Undo Paws. Finish a puzzle with 3 stars to earn one.");
        }
        Cell reverted = wrong.remove(wrong.size() - 1);
        g.setWrongCells(wrong);
        g.restoreHeart();
        g.touch();
        Instant now = clock.instant();
        GameStateDto state = toState(g, now);
        publish("UNDO", state);
        return new UndoResponse("Undo Paw used! Heart restored.", new CellDto(reverted.row(), reverted.col()), state);
    }

    @Transactional
    public GameStateDto pause(String gameId, String playerId) {
        GameSession g = lock(gameId, playerId);
        if (!g.isInProgress() || g.isPaused()) return toState(g, clock.instant());
        Instant now = clock.instant();
        g.pause(now);
        g.touch();
        GameStateDto state = toState(g, now);
        publish("PAUSED", state);
        return state;
    }

    @Transactional
    public GameStateDto resume(String gameId, String playerId) {
        GameSession g = lock(gameId, playerId);
        if (!g.isInProgress() || !g.isPaused()) return toState(g, clock.instant());
        Instant now = clock.instant();
        g.resume(now);
        g.touch();
        GameStateDto state = toState(g, now);
        publish("RESUMED", state);
        return state;
    }

    @Transactional
    public GameStateDto abandon(String gameId, String playerId) {
        GameSession g = lock(gameId, playerId);
        Instant now = clock.instant();
        if (g.isInProgress()) {
            finish(g, GameStatus.ABANDONED, now);
            g.touch();
            publish("ABANDONED", g, now);
        }
        return toState(g, now);
    }

    // ---------------------------------------------------------------- internals

    /** Ends the game and records statistics, history and (once) the Undo Paw reward. */
    private void finish(GameSession g, GameStatus result, Instant now) {
        // Elapsed time is read before the game is closed (this already excludes paused time),
        // and the same value is used for the star rating, the stats and the history record.
        long elapsed = g.elapsedMs(now);
        int stars = result == GameStatus.WON ? g.getDifficulty().starsFor(elapsed) : 0;
        g.end(result, now, stars);

        PlayerStatistics stats = statistics.findByPlayerId(g.getPlayerId()).orElseThrow();
        boolean awarded = false;
        switch (result) {
            case WON -> {
                stats.recordWin(g.getDifficulty(), stars, elapsed);
                if (stars == 3 && !g.isRewardGranted()) {
                    inventories.findByPlayerId(g.getPlayerId()).orElseThrow().award();
                    g.setRewardGranted(true);
                    awarded = true;
                }
            }
            case LOST -> stats.recordLoss(elapsed);
            default -> stats.recordAbandon(elapsed);
        }
        history.save(new GameHistory(g.getPlayerId(), g.getId(), g.getDifficulty(), result, stars, elapsed,
                g.cats().size(), g.getMistakes(), awarded, now));
    }

    private GameSession lock(String gameId, String playerId) {
        return sessions.findForUpdate(gameId, playerId).orElseThrow(GameService::notFound);
    }

    private void requireActive(GameSession g) {
        if (!g.isInProgress()) {
            throw new GameException(HttpStatus.CONFLICT, "GAME_OVER", "This game has already ended.");
        }
        if (g.isPaused()) {
            throw new GameException(HttpStatus.CONFLICT, "PAUSED", "The game is paused. Resume to keep playing.");
        }
    }

    private static GameException notFound() {
        return new GameException(HttpStatus.NOT_FOUND, "GAME_NOT_FOUND", "That game doesn't exist.");
    }

    private static String wrongMessage(Violation v) {
        return switch (v) {
            case ADJACENT -> "Cats need personal space: that tile touches another cat.";
            case ROW -> "That row already has a cat.";
            case COLUMN -> "That column already has a cat.";
            case TERRITORY -> "That territory already has a cat.";
            case NONE -> "Nope, that tile can't be right. The puzzle has only one answer.";
        };
    }

    private void publish(String type, GameSession g, Instant now) {
        publish(type, toState(g, now));
    }

    private void publish(String type, GameStateDto state) {
        events.publishEvent(new GameStateChanged(state.gameId(), new GameEvent(type, state)));
    }

    GameStateDto toState(GameSession g, Instant now) {
        Difficulty d = g.getDifficulty();
        int paws = inventories.findByPlayerId(g.getPlayerId()).map(UndoPawInventory::getBalance).orElse(0);
        return new GameStateDto(g.getId(), d.name(), d.label(), d.size(), d.size(), g.regions(),
                g.cats().stream().map(c -> new CellDto(c.row(), c.col())).toList(),
                g.wrongCells().stream().map(c -> new CellDto(c.row(), c.col())).toList(),
                g.getHearts(), GameSession.MAX_HEARTS, g.getMistakes(), g.getStatus().name(), g.isPaused(),
                g.elapsedMs(now), d.threeStarSeconds(), d.twoStarSeconds(), paws, g.getStars(),
                g.isRewardGranted(), g.getStateVersion());
    }
}
