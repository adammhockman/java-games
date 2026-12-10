package games.numberslide;

/** Grades a starting position by the fewest legal slides that reach the goal. */
public enum Difficulty {

    EASY("Easy", 1, 12),
    MEDIUM("Medium", 13, 24),
    HARD("Hard", 25, Integer.MAX_VALUE);

    private final String label;
    private final int minimum;
    private final int maximum;

    Difficulty(String label, int minimum, int maximum) {

        this.label = label;
        this.minimum = minimum;
        this.maximum = maximum;
    }

    /** @return the name shown on the game menu */
    public String label() {

        return label;
    }

    /** @return the range of shortest solutions shown below the difficulty name */
    public String moveRange() {

        if (this == HARD)
            return minimum + "+ moves";
        return minimum + "–" + maximum + " moves";
    }

    /**
     * Determines the difficulty of a measured shortest solution.
     *
     * @param moves optimal number of slides from the starting board
     * @return the difficulty offered for that board
     * @throws IllegalArgumentException if the position has no positive solution length
     */
    public static Difficulty forMoves(int moves) {

        if (moves < 1)
            throw new IllegalArgumentException("A starting puzzle must take at least one slide.");
        if (moves <= EASY.maximum)
            return EASY;
        if (moves <= MEDIUM.maximum)
            return MEDIUM;
        return HARD;
    }
}
