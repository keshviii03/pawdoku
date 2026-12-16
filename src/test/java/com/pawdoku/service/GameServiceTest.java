package com.pawdoku.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.pawdoku.domain.GameSession;
import com.pawdoku.domain.UndoPawInventory;
import com.pawdoku.engine.Difficulty;
import com.pawdoku.repository.GameHistoryRepository;
import com.pawdoku.repository.GameSessionRepository;
import com.pawdoku.repository.UndoPawInventoryRepository;
import com.pawdoku.web.Dtos.GameStateDto;
import com.pawdoku.web.Dtos.PlaceCatResponse;
import com.pawdoku.web.GameException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.util.ReflectionTestUtils;

@SpringBootTest
class GameServiceTest {
    @Autowired GameService games;
    @Autowired PlayerService players;
    @Autowired GameSessionRepository sessions;
    @Autowired UndoPawInventoryRepository inventories;
    @Autowired GameHistoryRepository history;
    @Autowired ObjectMapper mapper;

    String playerId;

    @BeforeEach
    void newPlayer() {
        playerId = players.ensurePlayer(null);
    }

    // ---- helpers ----
    private int[] solution(String gameId) { return sessions.findById(gameId).orElseThrow().solution(); }

    private void giveUndoPaws(int count) {
        UndoPawInventory inv = inventories.findByPlayerId(playerId).orElseThrow();
        for (int i = 0; i < count; i++) inv.award();
        inventories.save(inv);
    }

    /** A cell that is certainly not part of the solution (same row, shifted column). */
    private int[] wrongCell(String gameId, int row, int n) {
        return new int[]{row, (solution(gameId)[row] + 2) % n};
    }

    private GameStateDto solveWholeBoard(GameStateDto start) {
        int[] sol = solution(start.gameId());
        GameStateDto last = null;
        for (int r = 0; r < sol.length; r++) last = games.placeCat(start.gameId(), playerId, r, sol[r]).state();
        return last;
    }

    private void backdateStart(String gameId, long millis) {
        GameSession g = sessions.findById(gameId).orElseThrow();
        ReflectionTestUtils.setField(g, "startedAt", g.getStartedAt().minusMillis(millis));
        sessions.save(g);
    }

    // ---- tests ----

    @Test
    void startCreatesAHiddenSolutionBoard() throws Exception {
        for (Difficulty d : Difficulty.values()) {
            GameStateDto state = games.start(playerId, d);
            assertEquals(d.size(), state.size());
            assertEquals(d.size(), state.regions().length);
            assertEquals(3, state.hearts());
            assertEquals("IN_PROGRESS", state.status());
            assertTrue(state.cats().isEmpty());
            String json = mapper.writeValueAsString(state);
            assertFalse(json.toLowerCase().contains("solution"), "the solution must never be serialised");
        }
    }

    @Test
    void wrongPlacementCostsAHeartAndMarksTheTile() {
        GameStateDto start = games.start(playerId, Difficulty.KITTEN);
        int[] cell = wrongCell(start.gameId(), 0, 6);
        PlaceCatResponse res = games.placeCat(start.gameId(), playerId, cell[0], cell[1]);
        assertFalse(res.correct());
        assertEquals("WRONG", res.outcome());
        assertEquals(2, res.state().hearts());
        assertEquals(1, res.state().wrongCells().size());
        assertTrue(res.state().cats().isEmpty());
        // trying the same tile again is rejected without another penalty
        GameException again = assertThrows(GameException.class,
                () -> games.placeCat(start.gameId(), playerId, cell[0], cell[1]));
        assertEquals("ALREADY_TRIED", again.code());
        assertEquals(2, games.state(start.gameId(), playerId).hearts());
    }

    @Test
    void correctPlacementIsAcceptedAndRuleViolationsAreExplained() {
        GameStateDto start = games.start(playerId, Difficulty.KITTEN);
        int[] sol = solution(start.gameId());
        PlaceCatResponse ok = games.placeCat(start.gameId(), playerId, 0, sol[0]);
        assertTrue(ok.correct());
        assertEquals(1, ok.state().cats().size());
        // same row, different column -> wrong, and the reason must be a row conflict or adjacency
        int otherCol = (sol[0] + 3) % 6;
        PlaceCatResponse bad = games.placeCat(start.gameId(), playerId, 0, otherCol);
        assertFalse(bad.correct());
        assertTrue(bad.reason().equals("ROW") || bad.reason().equals("ADJACENT"));
    }

    @Test
    void threeMistakesEndTheGame() {
        GameStateDto start = games.start(playerId, Difficulty.KITTEN);
        int[] sol = solution(start.gameId());
        PlaceCatResponse last = null;
        for (int row = 0; row < 3; row++) last = games.placeCat(start.gameId(), playerId, row, (sol[row] + 2) % 6);
        assertEquals("LOST", last.outcome());
        assertEquals("LOST", last.state().status());
        assertEquals(0, last.state().hearts());
        GameException e = assertThrows(GameException.class, () -> games.placeCat(start.gameId(), playerId, 5, sol[5]));
        assertEquals("GAME_OVER", e.code());
        assertEquals(1, history.findByPlayerIdOrderByFinishedAtDesc(playerId,
                org.springframework.data.domain.PageRequest.of(0, 10)).size());
    }

    @Test
    void undoPawRestoresHeartRevertsTileAndIsConsumed() {
        giveUndoPaws(1);
        GameStateDto start = games.start(playerId, Difficulty.KITTEN);
        int[] cell = wrongCell(start.gameId(), 1, 6);
        games.placeCat(start.gameId(), playerId, cell[0], cell[1]);
        var undo = games.undo(start.gameId(), playerId);
        assertEquals(3, undo.state().hearts());
        assertTrue(undo.state().wrongCells().isEmpty());
        assertEquals(0, undo.state().undoPaws());
        assertEquals(cell[0], undo.revertedCell().row());
        assertEquals(cell[1], undo.revertedCell().col());
        // the reverted tile can be played again
        assertTrue(games.placeCat(start.gameId(), playerId, 1, solution(start.gameId())[1]).correct());
    }

    @Test
    void undoNeedsAPawAndAMistake() {
        GameStateDto start = games.start(playerId, Difficulty.KITTEN);
        assertEquals("NOTHING_TO_UNDO", assertThrows(GameException.class,
                () -> games.undo(start.gameId(), playerId)).code());
        int[] cell = wrongCell(start.gameId(), 0, 6);
        games.placeCat(start.gameId(), playerId, cell[0], cell[1]);
        assertEquals("NO_UNDO_PAWS", assertThrows(GameException.class,
                () -> games.undo(start.gameId(), playerId)).code());
        assertEquals(2, games.state(start.gameId(), playerId).hearts());
    }

    @Test
    void fastWinGivesThreeStarsAndExactlyOneUndoPaw() {
        GameStateDto start = games.start(playerId, Difficulty.KITTEN);
        GameStateDto won = solveWholeBoard(start);
        assertEquals("WON", won.status());
        assertEquals(3, won.stars());
        // regression: the finished state must carry the frozen completion time, and keep carrying it
        assertTrue(won.elapsedMs() > 0 && won.elapsedMs() < 90_000, "elapsedMs was " + won.elapsedMs());
        assertEquals(won.elapsedMs(), games.state(start.gameId(), playerId).elapsedMs());
        assertEquals(won.elapsedMs(), players.history(playerId, 5).get(0).elapsedMs());
        assertEquals(won.elapsedMs(), players.profile(playerId).bestTimesMs().get("KITTEN"));
        assertTrue(won.undoPawAwarded());
        assertEquals(1, won.undoPaws());

        // refreshing / re-reading / abandoning / retrying a move must not pay out again
        assertEquals(1, games.state(start.gameId(), playerId).undoPaws());
        assertEquals(1, games.abandon(start.gameId(), playerId).undoPaws());
        assertThrows(GameException.class, () -> games.placeCat(start.gameId(), playerId, 0, 0));
        var profile = players.profile(playerId);
        assertEquals(1, profile.undoPaws());
        assertEquals(1, profile.undoPawsEarned());
        assertEquals(3, profile.totalStars());
        assertEquals(1, profile.gamesWon());
        assertEquals(1, profile.gamesPlayed());
        assertTrue(profile.bestTimesMs().get("KITTEN") != null);
    }

    @Test
    void slowWinGivesFewerStarsAndNoReward() {
        GameStateDto start = games.start(playerId, Difficulty.KITTEN);
        backdateStart(start.gameId(), 100_000);   // 1:40 -> 2 stars
        GameStateDto won = solveWholeBoard(start);
        assertEquals(2, won.stars());
        assertTrue(won.elapsedMs() >= 100_000 && won.elapsedMs() < 105_000, "elapsedMs was " + won.elapsedMs());
        assertFalse(won.undoPawAwarded());
        assertEquals(0, won.undoPaws());

        GameStateDto second = games.start(playerId, Difficulty.KITTEN);
        backdateStart(second.gameId(), 200_000);  // 3:20 -> 1 star
        assertEquals(1, solveWholeBoard(second).stars());
        assertEquals(3, players.profile(playerId).totalStars());
    }

    @Test
    void starBoundaryIsDecidedByTheBackendClock() {
        GameStateDto start = games.start(playerId, Difficulty.KITTEN);
        backdateStart(start.gameId(), 90_000);    // exactly 1:30 -> no longer "under 1:30"
        assertEquals(2, solveWholeBoard(start).stars());
    }

    @Test
    void pausedTimeDoesNotCount() throws Exception {
        GameStateDto start = games.start(playerId, Difficulty.KITTEN);
        games.pause(start.gameId(), playerId);
        assertEquals("PAUSED", assertThrows(GameException.class,
                () -> games.placeCat(start.gameId(), playerId, 0, solution(start.gameId())[0])).code());
        Thread.sleep(400);
        GameStateDto resumed = games.resume(start.gameId(), playerId);
        assertTrue(resumed.elapsedMs() < 300, "paused time must be excluded, was " + resumed.elapsedMs());
    }

    @Test
    void startingANewGameAbandonsTheOldOne() {
        GameStateDto first = games.start(playerId, Difficulty.KITTEN);
        GameStateDto second = games.start(playerId, Difficulty.ALLEY_CAT);
        assertNotEquals(first.gameId(), second.gameId());
        assertEquals("ABANDONED", games.state(first.gameId(), playerId).status());
        assertEquals(second.gameId(), games.active(playerId).orElseThrow().gameId());
        assertEquals(1, players.profile(playerId).gamesAbandoned());
    }

    @Test
    void playersCannotAccessEachOthersGames() {
        GameStateDto mine = games.start(playerId, Difficulty.KITTEN);
        String intruder = players.ensurePlayer(null);
        assertEquals("GAME_NOT_FOUND", assertThrows(GameException.class,
                () -> games.state(mine.gameId(), intruder)).code());
        assertThrows(GameException.class, () -> games.placeCat(mine.gameId(), intruder, 0, 0));
        assertFalse(games.owns(mine.gameId(), intruder));
    }

    @Test
    void outOfBoundsMovesAreRejected() {
        GameStateDto start = games.start(playerId, Difficulty.KITTEN);
        assertEquals("OUT_OF_BOUNDS", assertThrows(GameException.class,
                () -> games.placeCat(start.gameId(), playerId, 6, 0)).code());
        assertEquals("OUT_OF_BOUNDS", assertThrows(GameException.class,
                () -> games.placeCat(start.gameId(), playerId, 0, -1)).code());
    }
}
