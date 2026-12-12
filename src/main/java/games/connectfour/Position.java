package games.connectfour;

/** An immutable seven-column rack. Bit zero in each column is its bottom hole. */
record Position(long coral, long gold, int turns) {
    static final int COLUMNS = 7;
    static final int ROWS = 6;
    private static final int STRIDE = ROWS + 1;
    private static final int[] STEPS = {1, STRIDE, STRIDE - 1, STRIDE + 1};

    Position() {
        this(0, 0, 0);
    }

    /** Returns the bit for a physical hole. The unused seventh bit separates columns. */
    static long hole(int col, int row) {
        return 1L << (col * STRIDE + row);
    }

    boolean coralTurn() {
        return (turns & 1) == 0;
    }

    /** Counts occupied holes from the floor to find where the next counter will rest. */
    int height(int col) {
        return Long.bitCount((coral | gold) >>> (col * STRIDE) & 63);
    }

    boolean hasRoom(int col) {
        return col >= 0 && col < COLUMNS && ((coral | gold) & hole(col, ROWS - 1)) == 0;
    }

    /** Drops the current player's counter into a column with available space. */
    Position drop(int col) {
        if (!hasRoom(col) || finished()) throw new IllegalStateException("Illegal drop in column " + col);
        long counter = hole(col, height(col));
        return coralTurn() ? new Position(coral | counter, gold, turns + 1)
                : new Position(coral, gold | counter, turns + 1);
    }

    /** Returns every hole in a winning run for the player who just moved, including runs of five. */
    long winningHoles() {
        long pieces = coralTurn() ? gold : coral;
        long result = 0;
        for (int step : STEPS) {
            long pairs = pieces & (pieces >>> step);
            long fours = pairs & (pairs >>> (2 * step));
            result |= fours | (fours << step) | (fours << (2 * step)) | (fours << (3 * step));
        }
        return result;
    }

    boolean finished() {
        return turns == COLUMNS * ROWS || winningHoles() != 0;
    }
}
