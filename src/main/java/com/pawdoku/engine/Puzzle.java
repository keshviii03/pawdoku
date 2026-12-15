package com.pawdoku.engine;

/**
 * A generated puzzle.
 *
 * @param size     board width/height (= number of cats = number of territories)
 * @param regions  regions[row][col] = territory id in [0, size)
 * @param solution solution[row] = column of the single cat in that row (unique solution)
 */
public record Puzzle(int size, int[][] regions, int[] solution) { }
