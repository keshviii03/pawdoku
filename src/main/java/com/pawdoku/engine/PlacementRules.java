package com.pawdoku.engine;

import java.util.Collection;

/** The Pawdoku placement rules: one cat per row, column and territory, and no touching cats. */
public final class PlacementRules {
    private PlacementRules() { }

    public enum Violation { NONE, ADJACENT, ROW, COLUMN, TERRITORY }

    /** Reports the first rule that placing a cat at (row, col) would break given the cats already placed. */
    public static Violation check(int[][] regions, Collection<Cell> cats, int row, int col) {
        for (Cell cat : cats) {
            if (Math.abs(cat.row() - row) <= 1 && Math.abs(cat.col() - col) <= 1) return Violation.ADJACENT;
        }
        for (Cell cat : cats) {
            if (cat.row() == row) return Violation.ROW;
            if (cat.col() == col) return Violation.COLUMN;
        }
        for (Cell cat : cats) {
            if (regions[cat.row()][cat.col()] == regions[row][col]) return Violation.TERRITORY;
        }
        return Violation.NONE;
    }

    /** True when exactly N cats are placed and every pair obeys all four spatial rules. */
    public static boolean isCompleteSolution(int[][] regions, java.util.List<Cell> cats) {
        int n = regions.length;
        if (cats.size() != n) return false;
        for (int i = 0; i < cats.size(); i++) {
            Cell cat = cats.get(i);
            if (cat.row() < 0 || cat.row() >= n || cat.col() < 0 || cat.col() >= n) return false;
            java.util.List<Cell> others = new java.util.ArrayList<>(cats);
            others.remove(i);
            if (check(regions, others, cat.row(), cat.col()) != Violation.NONE) return false;
        }
        return true;
    }
}
