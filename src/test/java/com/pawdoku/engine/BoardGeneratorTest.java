package com.pawdoku.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import org.junit.jupiter.api.Test;

class BoardGeneratorTest {

    private static final int BOARDS_PER_DIFFICULTY = 25;

    @Test
    void generatedBoardsSatisfyEveryRuleForAllDifficulties() {
        BoardGenerator generator = new BoardGenerator(new Random(2024));
        for (Difficulty d : Difficulty.values()) {
            for (int i = 0; i < BOARDS_PER_DIFFICULTY; i++) {
                assertBoardIsValid(generator.generate(d.size()), d.size());
            }
        }
    }

    @Test
    void boardsDifferBetweenGames() {
        BoardGenerator generator = new BoardGenerator(new Random(7));
        Set<String> layouts = new HashSet<>();
        for (int i = 0; i < 12; i++) layouts.add(CellCodec.encodeGrid(generator.generate(8).regions()));
        assertTrue(layouts.size() >= 11, "layouts should be (almost always) different, got " + layouts.size());
    }

    @Test
    void uniquenessIsConfirmedByAnIndependentBruteForceCounter() {
        // Counts solutions with a deliberately naive, separate implementation (no PuzzleSolver, no bitmasks).
        BoardGenerator generator = new BoardGenerator(new Random(99));
        int[][] sizes = {{6, 6}, {8, 4}, {10, 2}};
        for (int[] spec : sizes) {
            for (int i = 0; i < spec[1]; i++) {
                Puzzle p = generator.generate(spec[0]);
                assertEquals(1, bruteForceCount(p.regions(), 0, new ArrayList<>()),
                        "brute force must find exactly one solution for " + spec[0] + "x" + spec[0]);
            }
        }
    }

    private static int bruteForceCount(int[][] regions, int row, List<Cell> placed) {
        int n = regions.length;
        if (row == n) return 1;
        int total = 0;
        for (int col = 0; col < n; col++) {
            boolean legal = true;
            for (Cell c : placed) {
                boolean sameCol = c.col() == col;
                boolean sameRegion = regions[c.row()][c.col()] == regions[row][col];
                boolean touching = Math.abs(c.row() - row) <= 1 && Math.abs(c.col() - col) <= 1;
                if (sameCol || sameRegion || touching) { legal = false; break; }
            }
            if (!legal) continue;
            placed.add(new Cell(row, col));
            total += bruteForceCount(regions, row + 1, placed);
            placed.remove(placed.size() - 1);
        }
        return total;
    }

    @Test
    void solverRejectsBoardsWithMultipleSolutions() {
        // 4x4 with territories as plain horizontal stripes: every row is its own territory, so
        // the solver finds more than one valid arrangement.
        int[][] stripes = new int[4][4];
        for (int r = 0; r < 4; r++) for (int c = 0; c < 4; c++) stripes[r][c] = r;
        assertFalse(PuzzleSolver.hasUniqueSolution(stripes));
        assertEquals(2, PuzzleSolver.solve(stripes, 2).size());
    }

    @Test
    void placementRulesDetectEachViolation() {
        int[][] regions = new int[6][6];
        for (int r = 0; r < 6; r++) for (int c = 0; c < 6; c++) regions[r][c] = c; // vertical stripes
        List<Cell> cats = List.of(new Cell(2, 2));
        assertEquals(PlacementRules.Violation.ADJACENT, PlacementRules.check(regions, cats, 3, 3));
        assertEquals(PlacementRules.Violation.ADJACENT, PlacementRules.check(regions, cats, 2, 3));
        assertEquals(PlacementRules.Violation.ROW, PlacementRules.check(regions, cats, 2, 5));
        assertEquals(PlacementRules.Violation.COLUMN, PlacementRules.check(regions, cats, 5, 2));
        assertEquals(PlacementRules.Violation.NONE, PlacementRules.check(regions, cats, 4, 4));
    }

    @Test
    void territoryViolationIsReportedForSameColourCells() {
        int[][] regions = {
                {0, 0, 0, 1, 1, 1},
                {0, 0, 0, 1, 1, 1},
                {0, 0, 0, 1, 1, 1},
                {2, 2, 2, 3, 3, 3},
                {2, 2, 2, 3, 3, 3},
                {2, 2, 2, 3, 3, 3}};
        // (0,0) and (2,2): same territory, not same row/col, and 2 apart so not touching
        assertEquals(PlacementRules.Violation.TERRITORY,
                PlacementRules.check(regions, List.of(new Cell(0, 0)), 2, 2));
    }

    @Test
    void starThresholdsAreExactAtTheBoundaries() {
        // Kitten: 3 stars under 1:30, 2 stars 1:30-3:00, 1 star over 3:00
        assertEquals(3, Difficulty.KITTEN.starsFor(0));
        assertEquals(3, Difficulty.KITTEN.starsFor(89_999));
        assertEquals(2, Difficulty.KITTEN.starsFor(90_000));
        assertEquals(2, Difficulty.KITTEN.starsFor(180_999));
        assertEquals(1, Difficulty.KITTEN.starsFor(181_000));
        // Alley Cat: under 3:00 / 3:00-5:30 / over 5:30
        assertEquals(3, Difficulty.ALLEY_CAT.starsFor(179_999));
        assertEquals(2, Difficulty.ALLEY_CAT.starsFor(180_000));
        assertEquals(2, Difficulty.ALLEY_CAT.starsFor(330_999));
        assertEquals(1, Difficulty.ALLEY_CAT.starsFor(331_000));
        // Lion: under 5:00 / 5:00-8:30 / over 8:30
        assertEquals(3, Difficulty.LION.starsFor(299_999));
        assertEquals(2, Difficulty.LION.starsFor(300_000));
        assertEquals(2, Difficulty.LION.starsFor(510_999));
        assertEquals(1, Difficulty.LION.starsFor(511_000));
    }

    @Test
    void difficultyParserAcceptsCommonSpellings() {
        assertEquals(Difficulty.ALLEY_CAT, Difficulty.parse("ALLEY_CAT"));
        assertEquals(Difficulty.ALLEY_CAT, Difficulty.parse("alley-cat"));
        assertEquals(Difficulty.ALLEY_CAT, Difficulty.parse("Alley Cat"));
        assertEquals(Difficulty.LION, Difficulty.parse(" lion "));
        boolean threw = false;
        try { Difficulty.parse("dragon"); } catch (IllegalArgumentException e) { threw = true; }
        assertTrue(threw, "unknown difficulty must be rejected");
    }

    @Test
    void codecRoundTrips() {
        int[][] grid = new BoardGenerator(new Random(1)).generate(10).regions();
        assertEquals(CellCodec.encodeGrid(grid), CellCodec.encodeGrid(CellCodec.decodeGrid(CellCodec.encodeGrid(grid), 10)));
        List<Cell> cells = List.of(new Cell(0, 3), new Cell(9, 9));
        assertEquals(cells, CellCodec.decodeCells(CellCodec.encodeCells(cells)));
        assertTrue(CellCodec.decodeCells("").isEmpty());
    }

    // ---- helpers ----

    private static void assertBoardIsValid(Puzzle puzzle, int n) {
        int[][] regions = puzzle.regions();
        int[] solution = puzzle.solution();
        assertEquals(n, puzzle.size());
        assertEquals(n, regions.length);

        // exactly N territories, ids 0..N-1, every territory connected
        Set<Integer> ids = new HashSet<>();
        for (int[] row : regions) for (int id : row) { assertTrue(id >= 0 && id < n); ids.add(id); }
        assertEquals(n, ids.size());
        for (int id = 0; id < n; id++) assertTrue(isConnected(regions, id), "territory " + id + " must be connected");

        // the stored solution obeys all four rules and has one cat per territory
        List<Cell> cats = new ArrayList<>();
        for (int r = 0; r < n; r++) cats.add(new Cell(r, solution[r]));
        assertTrue(PlacementRules.isCompleteSolution(regions, cats), "solution must satisfy every rule");
        Set<Integer> catRegions = new HashSet<>();
        Set<Integer> catCols = new HashSet<>();
        for (Cell c : cats) { catRegions.add(regions[c.row()][c.col()]); catCols.add(c.col()); }
        assertEquals(n, catRegions.size());
        assertEquals(n, catCols.size());

        // and it is the ONLY solution
        List<int[]> all = PuzzleSolver.solve(regions, 5);
        assertEquals(1, all.size());
        assertTrue(java.util.Arrays.equals(all.get(0), solution));
    }

    private static boolean isConnected(int[][] regions, int id) {
        int n = regions.length;
        int total = 0;
        int[] start = null;
        for (int r = 0; r < n; r++) for (int c = 0; c < n; c++) if (regions[r][c] == id) { total++; if (start == null) start = new int[]{r, c}; }
        boolean[][] seen = new boolean[n][n];
        ArrayDeque<int[]> q = new ArrayDeque<>();
        q.add(start);
        seen[start[0]][start[1]] = true;
        int reached = 0;
        int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        while (!q.isEmpty()) {
            int[] cur = q.poll();
            reached++;
            for (int[] d : dirs) {
                int r = cur[0] + d[0], c = cur[1] + d[1];
                if (r < 0 || r >= n || c < 0 || c >= n || seen[r][c] || regions[r][c] != id) continue;
                seen[r][c] = true;
                q.add(new int[]{r, c});
            }
        }
        return reached == total;
    }
}
