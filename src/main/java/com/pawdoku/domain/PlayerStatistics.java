package com.pawdoku.domain;

import com.pawdoku.engine.Difficulty;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "player_statistics")
public class PlayerStatistics {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 36)
    private String playerId;

    private int totalStars;
    private int gamesPlayed;
    private int gamesWon;
    private int gamesLost;
    private int gamesAbandoned;
    private int threeStarWins;
    private long totalPlayTimeMs;
    private Long bestTimeKittenMs;
    private Long bestTimeAlleyCatMs;
    private Long bestTimeLionMs;

    protected PlayerStatistics() { }

    public PlayerStatistics(String playerId) { this.playerId = playerId; }

    public String getPlayerId() { return playerId; }
    public int getTotalStars() { return totalStars; }
    public int getGamesPlayed() { return gamesPlayed; }
    public int getGamesWon() { return gamesWon; }
    public int getGamesLost() { return gamesLost; }
    public int getGamesAbandoned() { return gamesAbandoned; }
    public int getThreeStarWins() { return threeStarWins; }
    public long getTotalPlayTimeMs() { return totalPlayTimeMs; }

    public void recordWin(Difficulty difficulty, int stars, long elapsedMs) {
        gamesPlayed++;
        gamesWon++;
        totalStars += stars;
        if (stars == 3) threeStarWins++;
        totalPlayTimeMs += elapsedMs;
        Long best = bestTime(difficulty);
        if (best == null || elapsedMs < best) setBestTime(difficulty, elapsedMs);
    }

    public void recordLoss(long elapsedMs) {
        gamesPlayed++;
        gamesLost++;
        totalPlayTimeMs += elapsedMs;
    }

    public void recordAbandon(long elapsedMs) {
        gamesPlayed++;
        gamesAbandoned++;
        totalPlayTimeMs += elapsedMs;
    }

    public Long bestTime(Difficulty d) {
        return switch (d) {
            case KITTEN -> bestTimeKittenMs;
            case ALLEY_CAT -> bestTimeAlleyCatMs;
            case LION -> bestTimeLionMs;
        };
    }

    private void setBestTime(Difficulty d, long ms) {
        switch (d) {
            case KITTEN -> bestTimeKittenMs = ms;
            case ALLEY_CAT -> bestTimeAlleyCatMs = ms;
            case LION -> bestTimeLionMs = ms;
        }
    }
}
