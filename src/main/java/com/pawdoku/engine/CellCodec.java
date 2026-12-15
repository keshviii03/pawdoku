package com.pawdoku.engine;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/** Compact string encodings used to persist board data in single database columns. */
public final class CellCodec {
    private CellCodec() { }

    public static String encodeCells(Collection<Cell> cells) {
        StringBuilder sb = new StringBuilder();
        for (Cell c : cells) {
            if (sb.length() > 0) sb.append(',');
            sb.append(c.row()).append(':').append(c.col());
        }
        return sb.toString();
    }

    public static List<Cell> decodeCells(String data) {
        List<Cell> out = new ArrayList<>();
        if (data == null || data.isBlank()) return out;
        for (String part : data.split(",")) {
            String[] rc = part.split(":");
            out.add(new Cell(Integer.parseInt(rc[0]), Integer.parseInt(rc[1])));
        }
        return out;
    }

    /** Encodes small non-negative ints (0..35) as one base-36 character each. */
    public static String encodeInts(int[] values) {
        StringBuilder sb = new StringBuilder(values.length);
        for (int v : values) sb.append(Character.forDigit(v, 36));
        return sb.toString();
    }

    public static int[] decodeInts(String data) {
        int[] out = new int[data.length()];
        for (int i = 0; i < out.length; i++) out[i] = Character.digit(data.charAt(i), 36);
        return out;
    }

    public static String encodeGrid(int[][] grid) {
        StringBuilder sb = new StringBuilder();
        for (int[] row : grid) sb.append(encodeInts(row));
        return sb.toString();
    }

    public static int[][] decodeGrid(String data, int size) {
        int[][] grid = new int[size][size];
        for (int r = 0; r < size; r++) {
            for (int c = 0; c < size; c++) grid[r][c] = Character.digit(data.charAt(r * size + c), 36);
        }
        return grid;
    }
}
