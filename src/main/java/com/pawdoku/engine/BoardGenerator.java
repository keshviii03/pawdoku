package com.pawdoku.engine;

import java.security.SecureRandom;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Generates Pawdoku boards that always have exactly one solution.
 *
 * <ol>
 *   <li>Randomised backtracking places N cats (one per row/column, none touching).</li>
 *   <li>Randomised multi-source flood-fill grows N connected territories, one around each cat.</li>
 *   <li>A backtracking solver counts solutions. If a second solution exists, one cell of that
 *       alternative is moved into a neighbouring territory (keeping every territory connected and
 *       the intended cats in place), which invalidates it. This repeats until the board is unique.</li>
 * </ol>
 */
public class BoardGenerator {
    private static final int[][] DIRS = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
    private static final int REPAIR_LIMIT = 400;
    private static final int GROWTH_ATTEMPTS_PER_SOLUTION = 30;

    private final Random random;

    public BoardGenerator() { this(new SecureRandom()); }

    public BoardGenerator(Random random) { this.random = random; }

    public Puzzle generate(int n) {
        if (n < 4 || n > 12) throw new IllegalArgumentException("Board size must be between 4 and 12");
        while (true) {
            int[] solution = randomPlacement(n);
            for (int attempt = 0; attempt < GROWTH_ATTEMPTS_PER_SOLUTION; attempt++) {
                int[][] regions = growRegions(n, solution);
                if (makeUnique(n, regions, solution)) return new Puzzle(n, regions, solution);
            }
        }
    }

    // ---- step 1: cats -------------------------------------------------------------------------

    private int[] randomPlacement(int n) {
        int[] cols = new int[n];
        if (!place(n, 0, cols, 0)) throw new IllegalStateException("No placement exists for n=" + n);
        return cols;
    }

    private boolean place(int n, int row, int[] cols, int usedMask) {
        if (row == n) return true;
        List<Integer> order = new ArrayList<>();
        for (int c = 0; c < n; c++) order.add(c);
        Collections.shuffle(order, random);
        for (int c : order) {
            if ((usedMask & (1 << c)) != 0) continue;
            if (row > 0 && Math.abs(c - cols[row - 1]) <= 1) continue;
            cols[row] = c;
            if (place(n, row + 1, cols, usedMask | (1 << c))) return true;
        }
        return false;
    }

    // ---- step 2: territories ------------------------------------------------------------------

    private int[][] growRegions(int n, int[] solution) {
        int[][] regions = new int[n][n];
        for (int[] row : regions) Arrays.fill(row, -1);
        List<List<int[]>> cells = new ArrayList<>();
        for (int r = 0; r < n; r++) {
            regions[r][solution[r]] = r;
            List<int[]> list = new ArrayList<>();
            list.add(new int[]{r, solution[r]});
            cells.add(list);
        }
        List<Integer> active = new ArrayList<>();
        for (int r = 0; r < n; r++) active.add(r);
        int unassigned = n * n - n;
        while (unassigned > 0 && !active.isEmpty()) {
            int pick = random.nextInt(active.size());
            int region = active.get(pick);
            List<int[]> free = freeNeighbours(regions, cells.get(region), n);
            if (free.isEmpty()) {
                active.remove(pick);
                continue;
            }
            int[] cell = free.get(random.nextInt(free.size()));
            regions[cell[0]][cell[1]] = region;
            cells.get(region).add(cell);
            unassigned--;
        }
        return regions;
    }

    private List<int[]> freeNeighbours(int[][] regions, List<int[]> owned, int n) {
        List<int[]> free = new ArrayList<>();
        for (int[] cell : owned) {
            for (int[] d : DIRS) {
                int r = cell[0] + d[0], c = cell[1] + d[1];
                if (r >= 0 && r < n && c >= 0 && c < n && regions[r][c] == -1) free.add(new int[]{r, c});
            }
        }
        return free;
    }

    // ---- step 3: uniqueness -------------------------------------------------------------------

    private boolean makeUnique(int n, int[][] regions, int[] solution) {
        for (int i = 0; i < REPAIR_LIMIT; i++) {
            List<int[]> solutions = PuzzleSolver.solve(regions, 2);
            if (solutions.size() == 1) return true;
            int[] other = Arrays.equals(solutions.get(0), solution) ? solutions.get(1) : solutions.get(0);
            if (!breakAlternative(n, regions, solution, other)) return false;
        }
        return false;
    }

    /** Moves one cell of the alternative solution into a neighbouring territory so it no longer fits. */
    private boolean breakAlternative(int n, int[][] regions, int[] intended, int[] alternative) {
        List<Integer> rows = new ArrayList<>();
        for (int r = 0; r < n; r++) if (alternative[r] != intended[r]) rows.add(r);
        Collections.shuffle(rows, random);
        for (int r : rows) {
            int c = alternative[r];
            int from = regions[r][c];
            List<int[]> dirs = new ArrayList<>(Arrays.asList(DIRS));
            Collections.shuffle(dirs, random);
            for (int[] d : dirs) {
                int nr = r + d[0], nc = c + d[1];
                if (nr < 0 || nr >= n || nc < 0 || nc >= n) continue;
                int to = regions[nr][nc];
                if (to == from) continue;
                if (!staysConnectedWithout(regions, n, from, r, c)) continue;
                regions[r][c] = to;
                return true;
            }
        }
        return false;
    }

    /** True if territory {@code region} stays non-empty and connected after removing (r, c). */
    private boolean staysConnectedWithout(int[][] regions, int n, int region, int r, int c) {
        int total = 0;
        int[] start = null;
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < n; j++) {
                if (regions[i][j] == region && !(i == r && j == c)) {
                    total++;
                    if (start == null) start = new int[]{i, j};
                }
            }
        }
        if (total == 0) return false;
        boolean[][] seen = new boolean[n][n];
        ArrayDeque<int[]> queue = new ArrayDeque<>();
        queue.add(start);
        seen[start[0]][start[1]] = true;
        int reached = 0;
        while (!queue.isEmpty()) {
            int[] cur = queue.poll();
            reached++;
            for (int[] d : DIRS) {
                int i = cur[0] + d[0], j = cur[1] + d[1];
                if (i < 0 || i >= n || j < 0 || j >= n || seen[i][j]) continue;
                if (regions[i][j] != region || (i == r && j == c)) continue;
                seen[i][j] = true;
                queue.add(new int[]{i, j});
            }
        }
        return reached == total;
    }
}
