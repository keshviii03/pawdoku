package com.pawdoku.engine;

import java.util.Locale;

/** The three Pawdoku difficulty levels with their grid size and star thresholds (in whole seconds). */
public enum Difficulty {
    KITTEN("Kitten", 6, 90, 180),          // 3 stars < 1:30, 2 stars 1:30-3:00, 1 star > 3:00
    ALLEY_CAT("Alley Cat", 8, 180, 330),   // 3 stars < 3:00, 2 stars 3:00-5:30, 1 star > 5:30
    LION("Lion", 10, 300, 510);            // 3 stars < 5:00, 2 stars 5:00-8:30, 1 star > 8:30

    private final String label;
    private final int size;
    private final int threeStarSeconds;
    private final int twoStarSeconds;

    Difficulty(String label, int size, int threeStarSeconds, int twoStarSeconds) {
        this.label = label;
        this.size = size;
        this.threeStarSeconds = threeStarSeconds;
        this.twoStarSeconds = twoStarSeconds;
    }

    public String label() { return label; }
    /** Grid width/height; also the number of cats and territories. */
    public int size() { return size; }
    public int threeStarSeconds() { return threeStarSeconds; }
    public int twoStarSeconds() { return twoStarSeconds; }

    /**
     * Star rating for a completion time. Time is compared in whole elapsed seconds (the same
     * value the player sees on the clock): under the 3-star limit = 3, up to and including the
     * 2-star limit = 2, anything slower = 1.
     */
    public int starsFor(long elapsedMs) {
        long seconds = Math.max(0, elapsedMs) / 1000;
        if (seconds < threeStarSeconds) return 3;
        if (seconds <= twoStarSeconds) return 2;
        return 1;
    }

    /** Lenient parser: accepts ALLEY_CAT, alley-cat, "Alley Cat", etc. */
    public static Difficulty parse(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("Difficulty is required (KITTEN, ALLEY_CAT or LION).");
        }
        String normalised = raw.trim().toUpperCase(Locale.ROOT).replace('-', '_').replace(' ', '_');
        try {
            return valueOf(normalised);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Unknown difficulty '" + raw + "'. Use KITTEN, ALLEY_CAT or LION.");
        }
    }
}
