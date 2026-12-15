package com.pawdoku.domain;

import com.pawdoku.engine.Difficulty;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/** One immutable record per finished game (won, lost or abandoned). */
@Entity
@Table(name = "game_history")
public class GameHistory {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 36)
    private String playerId;

    @Column(nullable = false, unique = true, length = 36)
    private String gameId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Difficulty difficulty;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private GameStatus result;

    private int stars;
    private long elapsedMs;
    private int catsPlaced;
    private int mistakes;
    private boolean undoPawAwarded;

    @Column(nullable = false)
    private Instant finishedAt;

    protected GameHistory() { }

    public GameHistory(String playerId, String gameId, Difficulty difficulty, GameStatus result, int stars,
                       long elapsedMs, int catsPlaced, int mistakes, boolean undoPawAwarded, Instant finishedAt) {
        this.playerId = playerId;
        this.gameId = gameId;
        this.difficulty = difficulty;
        this.result = result;
        this.stars = stars;
        this.elapsedMs = elapsedMs;
        this.catsPlaced = catsPlaced;
        this.mistakes = mistakes;
        this.undoPawAwarded = undoPawAwarded;
        this.finishedAt = finishedAt;
    }

    public String getGameId() { return gameId; }
    public Difficulty getDifficulty() { return difficulty; }
    public GameStatus getResult() { return result; }
    public int getStars() { return stars; }
    public long getElapsedMs() { return elapsedMs; }
    public int getCatsPlaced() { return catsPlaced; }
    public int getMistakes() { return mistakes; }
    public boolean isUndoPawAwarded() { return undoPawAwarded; }
    public Instant getFinishedAt() { return finishedAt; }
}
