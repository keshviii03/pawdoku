package com.pawdoku.engine;

import java.util.ArrayList;
import java.util.List;

/** Backtracking solver used both to validate generated boards and to prove they are unique. */
public final class PuzzleSolver {
    private PuzzleSolver() { }

    /** Finds up to {@code limit} solutions; each is an array mapping row to the cat's column. */
    public static List<int[]> solve(int[][] regions, int limit) {
        int n = regions.length;
        List<int[]> found = new ArrayList<>();
        search(regions, n, 0, new int[n], 0, 0, found, limit);
        return found;
    }

    public static boolean hasUniqueSolution(int[][] regions) {
        return solve(regions, 2).size() == 1;
    }

    private static void search(int[][] regions, int n, int row, int[] cols, int colMask, int regionMask,
                               List<int[]> found, int limit) {
        if (found.size() >= limit) return;
        if (row == n) {
            found.add(cols.clone());
            return;
        }
        for (int c = 0; c < n; c++) {
            if ((colMask & (1 << c)) != 0) continue;
            if (row > 0 && Math.abs(c - cols[row - 1]) <= 1) continue; // touching the cat above (incl. diagonals)
            int region = regions[row][c];
            if ((regionMask & (1 << region)) != 0) continue;
            cols[row] = c;
            search(regions, n, row + 1, cols, colMask | (1 << c), regionMask | (1 << region), found, limit);
            if (found.size() >= limit) return;
        }
    }
}
