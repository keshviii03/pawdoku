package com.pawdoku.domain;

import com.pawdoku.engine.Cell;
import com.pawdoku.engine.CellCodec;
import com.pawdoku.engine.Difficulty;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

/**
 * Server-side state of one game, including the hidden solution. The solution column is never
 * mapped into any DTO, so it can never reach the browser.
 */
@Entity
@Table(name = "game_sessions")
public class GameSession {
    public static final int MAX_HEARTS = 3;

    @Id
    @Column(length = 36)
    private String id;

    @Column(nullable = false, length = 36)
    private String playerId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Difficulty difficulty;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private GameStatus status = GameStatus.IN_PROGRESS;

    @Column(nullable = false, length = 200)
    private String regionsData;

    @Column(nullable = false, length = 64)
    private String solutionData;

    @Column(nullable = false, length = 1000)
    private String catsData = "";

    /** Wrong guesses still showing on the board, oldest first (the last one is what Undo Paw reverts). */
    @Column(nullable = false, length = 1000)
    private String wrongData = "";

    private int hearts = MAX_HEARTS;
    private int mistakes;
    private int undosUsed;
    private int stateVersion;

    @Column(nullable = false)
    private Instant startedAt;
    private Instant endedAt;
    private Instant pausedAt;
    private long pausedTotalMs;
    private long finalElapsedMs;
    private int stars;
    private boolean rewardGranted;

    protected GameSession() { }

    public GameSession(String id, String playerId, Difficulty difficulty, String regionsData, String solutionData,
                       Instant startedAt) {
        this.id = id;
        this.playerId = playerId;
        this.difficulty = difficulty;
        this.regionsData = regionsData;
        this.solutionData = solutionData;
        this.startedAt = startedAt;
    }

    // ---- accessors ----
    public String getId() { return id; }
    public String getPlayerId() { return playerId; }
    public Difficulty getDifficulty() { return difficulty; }
    public GameStatus getStatus() { return status; }
    public int getHearts() { return hearts; }
    public int getMistakes() { return mistakes; }
    public int getStateVersion() { return stateVersion; }
    public Instant getStartedAt() { return startedAt; }
    public Instant getEndedAt() { return endedAt; }
    public Instant getPausedAt() { return pausedAt; }
    public int getStars() { return stars; }
    public boolean isRewardGranted() { return rewardGranted; }
    public boolean isInProgress() { return status == GameStatus.IN_PROGRESS; }
    public boolean isPaused() { return pausedAt != null; }

    public int[][] regions() { return CellCodec.decodeGrid(regionsData, difficulty.size()); }
    public int[] solution() { return CellCodec.decodeInts(solutionData); }
    public List<Cell> cats() { return CellCodec.decodeCells(catsData); }
    public List<Cell> wrongCells() { return CellCodec.decodeCells(wrongData); }

    // ---- mutations ----
    public void setCats(List<Cell> cats) { this.catsData = CellCodec.encodeCells(cats); }
    public void setWrongCells(List<Cell> cells) { this.wrongData = CellCodec.encodeCells(cells); }
    public void loseHeart() { hearts--; mistakes++; }
    public void restoreHeart() { hearts++; undosUsed++; }
    public void touch() { stateVersion++; }
    public void setRewardGranted(boolean rewardGranted) { this.rewardGranted = rewardGranted; }

    public void pause(Instant now) {
        if (pausedAt == null) pausedAt = now;
    }

    public void resume(Instant now) {
        if (pausedAt != null) {
            pausedTotalMs += Duration.between(pausedAt, now).toMillis();
            pausedAt = null;
        }
    }

    public void end(GameStatus result, Instant now, int stars) {
        resume(now);
        // Freeze the clock BEFORE marking the game ended: elapsedMs() returns finalElapsedMs once endedAt is set.
        this.finalElapsedMs = elapsedMs(now);
        this.status = result;
        this.endedAt = now;
        this.stars = stars;
    }

    /** Playing time: wall clock since start minus time spent paused. Frozen once the game has ended. */
    public long elapsedMs(Instant now) {
        if (endedAt != null) return finalElapsedMs;
        Instant until = pausedAt != null ? pausedAt : now;
        return Math.max(0, Duration.between(startedAt, until).toMillis() - pausedTotalMs);
    }
}
