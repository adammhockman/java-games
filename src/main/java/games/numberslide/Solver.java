package games.numberslide;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CancellationException;

/**
 * Finds a shortest sequence of tile slides to the row-major goal with the blank
 * in the lower right corner. Iterative-deepening A* (IDA*) searches one path at
 * a time. Its lower bound is the total Manhattan distance of the numbered tiles.
 */
public class Solver {

    /** Snapshot from which {@link #solution()} can replay the moves more than once. */
    private final Board initial;

    /** Row-major source squares of the solution, or null when parity rules out the goal. */
    private final int[] moves;

    /**
     * Takes a snapshot of the initial board and solves it. Later changes to the
     * player's board do not affect the returned solution.
     *
     * @param initial starting board
     * @throws IllegalArgumentException if the board is null or its tiles are invalid
     * @throws CancellationException if the calling thread is interrupted
     */
    public Solver(Board initial) {

        if (initial == null)
            throw new IllegalArgumentException("Initial board provided is null");

        this.initial = initial.copy();
        this.moves = shortestMoves(this.initial.tileValues(), initial.dimension());
    }

    /**
     * Indicates whether the initial board cannot reach the goal by legal slides.
     *
     * @return true if the starting arrangement has the wrong parity
     */
    public boolean unsolvable() {

        return moves == null;
    }

    /**
     * Replays the shortest sequence as independent board snapshots. The first
     * board is the starting position and the last board is the goal.
     *
     * @return boards in playback order, or null for an unsolvable puzzle
     */
    public Iterable<Board> solution() {

        if (unsolvable())
            return null;

        Board board = initial.copy();
        int size = board.dimension();
        List<Board> boards = new ArrayList<>(moves.length + 1);
        boards.add(board.copy());
        for (int source : moves) {
            board.zeroSwapTile(source / size, source % size);
            boards.add(board.copy());
        }
        return boards;
    }

    /**
     * Searches a snapshot and returns the source square of each tile to slide
     * into the blank. Squares are numbered in row-major order, starting at zero.
     *
     * @param tiles row-major tile values with zero for the blank
     * @param size number of rows and columns
     * @return a shortest sequence of slides, empty at the goal or null if unreachable
     * @throws IllegalArgumentException if the tiles are not a permutation for this size
     * @throws CancellationException if the calling thread is interrupted during the search
     */
    static int[] shortestMoves(int[] tiles, int size) {

        checkInterrupted();
        if (!isSolvable(tiles, size))
            return null;

        return new Search(tiles, size).findMoves();
    }

    /**
     * Checks whether the position has the same parity as the goal. Count an
     * inversion for each pair of numbered tiles that appears in reverse order.
     * An odd-width board needs even inversion parity. For an even width, the
     * inversion count plus the blank's row from the bottom (starting at one)
     * must be odd.
     *
     * @param tiles row-major tile values with zero for the blank
     * @param size number of rows and columns
     * @return true if the goal is reachable
     * @throws IllegalArgumentException if a tile is missing, duplicated or outside the board's range
     */
    static boolean isSolvable(int[] tiles, int size) {

        if (size < 1 || tiles == null || tiles.length != (long) size * size)
            throw new IllegalArgumentException("Tile count must match the square board size");

        boolean[] seen = new boolean[tiles.length];
        boolean oddInversions = false;
        int blankRowFromBottom = 0;
        for (int square = 0; square < tiles.length; square++) {
            int tile = tiles[square];
            if (tile < 0 || tile >= tiles.length || seen[tile])
                throw new IllegalArgumentException("Invalid or duplicate tile: " + tile);
            seen[tile] = true;

            if (tile == 0) {
                blankRowFromBottom = size - square / size;
                continue;
            }
            for (int earlier = 0; earlier < square; earlier++) {
                if (tiles[earlier] > tile)
                    oddInversions = !oddInversions;
            }
        }

        if (size % 2 == 1)
            return !oddInversions;

        return oddInversions == (blankRowFromBottom % 2 == 0);
    }

    /** Allows the worker to abandon a search without clearing its interrupt flag. */
    private static void checkInterrupted() {

        if (Thread.currentThread().isInterrupted())
            throw new CancellationException("Number Slide solve cancelled");
    }

    /**
     * Holds one mutable arrangement for IDA*. Only the tiles, the current path
     * and board geometry are stored. Display boards are unnecessary during search.
     */
    private static class Search {

        /** Successful search result, distinct from every nonnegative cost bound. */
        private static final int FOUND = -1;

        /** Current arrangement in row-major order, with zero at the blank. */
        private final int[] tiles;

        /** Manhattan contribution of a numbered tile at a given row-major square. */
        private final int[][] distance;

        /** Squares from which a tile can legally slide into each blank position. */
        private final int[][] neighbors;

        /** Source square of each slide along the path explored in the current iteration. */
        private int[] path;

        /**
         * Precomputes legal blank moves and each tile's distance from every square.
         *
         * @param initial validated starting arrangement in row-major order
         * @param size number of rows and columns
         */
        private Search(int[] initial, int size) {

            tiles = initial.clone();
            neighbors = new int[tiles.length][];
            distance = new int[tiles.length][tiles.length];

            for (int square = 0; square < tiles.length; square++) {
                int row = square / size;
                int col = square % size;
                int[] adjacent = new int[4];
                int count = 0;
                if (row > 0)        adjacent[count++] = square - size;
                if (row < size - 1) adjacent[count++] = square + size;
                if (col > 0)        adjacent[count++] = square - 1;
                if (col < size - 1) adjacent[count++] = square + 1;
                neighbors[square] = Arrays.copyOf(adjacent, count);

                for (int tile = 1; tile < tiles.length; tile++) {
                    int goalRow = (tile - 1) / size;
                    int goalCol = (tile - 1) % size;
                    distance[tile][square] = Math.abs(row - goalRow) + Math.abs(col - goalCol);
                }
            }
        }

        /**
         * Starts at the Manhattan lower bound and raises the limit to the lowest
         * cost that the previous iteration pruned. Since the lower bound never
         * overestimates, the first goal reached has the fewest possible slides.
         *
         * @return source squares of the tiles along the winning path
         */
        private int[] findMoves() {

            int blank = 0;
            int manhattan = 0;
            for (int square = 0; square < tiles.length; square++) {
                if (tiles[square] == 0)
                    blank = square;
                else
                    manhattan += distance[tiles[square]][square];
            }

            int bound = manhattan;
            while (true) {
                path = new int[bound];
                int nextBound = search(blank, -1, 0, manhattan, bound);
                if (nextBound == FOUND)
                    return path;
                bound = nextBound;
            }
        }

        /**
         * Tries each legal slide, then undoes it before trying its sibling.
         * Only the moving tile changes its contribution to the Manhattan sum.
         * Reversing the last slide immediately cannot appear on a shortest path.
         *
         * @param blank current empty square
         * @param previous blank square before the previous slide, or -1 at the start
         * @param depth number of slides made
         * @param manhattan remaining Manhattan distance
         * @param bound largest estimated total move count admitted in this iteration
         * @return FOUND at the goal, or the smallest estimated cost above the bound
         */
        private int search(int blank, int previous, int depth, int manhattan, int bound) {

            checkInterrupted();
            int cost = depth + manhattan;
            if (cost > bound)
                return cost;
            if (manhattan == 0)
                return FOUND;

            int nextBound = Integer.MAX_VALUE;
            for (int source : neighbors[blank]) {
                if (source == previous)
                    continue;

                int tile = tiles[source];
                int nextDistance = manhattan - distance[tile][source] + distance[tile][blank];
                tiles[blank] = tile;
                tiles[source] = 0;
                path[depth] = source;
                int result = search(source, blank, depth + 1, nextDistance, bound);
                tiles[source] = tile;
                tiles[blank] = 0;

                if (result == FOUND)
                    return FOUND;
                nextBound = Math.min(nextBound, result);
            }
            return nextBound;
        }
    }
}
