package com.pawdoku.web;

import java.util.List;
import java.util.Map;

/** JSON contracts shared by the REST controllers and the WebSocket events. None of them carry the solution. */
public final class Dtos {
    private Dtos() { }

    public record CellDto(int row, int col) { }

    public record GameStateDto(
            String gameId,
            String difficulty,
            String difficultyLabel,
            int size,
            int catsRequired,
            int[][] regions,
            List<CellDto> cats,
            List<CellDto> wrongCells,
            int hearts,
            int maxHearts,
            int mistakes,
            String status,
            boolean paused,
            long elapsedMs,
            int threeStarSeconds,
            int twoStarSeconds,
            int undoPaws,
            int stars,
            boolean undoPawAwarded,
            int version) { }

    public record PlaceCatRequest(@jakarta.validation.constraints.NotNull Integer row,
                                  @jakarta.validation.constraints.NotNull Integer col) { }

    /** outcome: CORRECT, WRONG, WON or LOST. reason: ADJACENT, ROW, COLUMN, TERRITORY or NONE (wrong but rule-legal). */
    public record PlaceCatResponse(String outcome, boolean correct, String reason, String message, CellDto cell,
                                   GameStateDto state) { }

    public record UndoResponse(String message, CellDto revertedCell, GameStateDto state) { }

    public record GameEvent(String type, GameStateDto state) { }

    public record DifficultyDto(String id, String label, int size, int cats, int threeStarSeconds,
                                int twoStarSeconds) { }

    public record PlayerProfileDto(
            String playerId,
            int totalStars,
            int undoPaws,
            int undoPawsEarned,
            int undoPawsUsed,
            int gamesPlayed,
            int gamesWon,
            int gamesLost,
            int gamesAbandoned,
            int threeStarWins,
            double winRate,
            long totalPlayTimeMs,
            Map<String, Long> bestTimesMs,
            String activeGameId) { }

    public record GameHistoryDto(String gameId, String difficulty, String result, int stars, long elapsedMs,
                                 int catsPlaced, int mistakes, boolean undoPawAwarded, String finishedAt) { }

    public record ErrorResponse(String code, String message) { }
}
