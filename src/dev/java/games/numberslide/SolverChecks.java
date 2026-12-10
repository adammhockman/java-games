package games.numberslide;

import edu.princeton.cs.algs4.StdRandom;

import java.util.Arrays;
import java.util.Locale;
import java.util.concurrent.CancellationException;
import java.util.concurrent.atomic.AtomicBoolean;

/** Checks shortest solutions, solvability, and cancellation without drawing any windows. */
final class SolverChecks {

    private SolverChecks() {}

    /**
     * Replays the routes returned by the production search. The shallow boards
     * have independently known distances. The larger collection covers every
     * starting position available from the game's 4x4 and 5x5 menus.
     *
     * @throws InterruptedException if the developer run is interrupted
     */
    static void run() throws InterruptedException {

        for (int size = 3; size <= 5; size++) {
            Board goal = Board.identity(size);
            checkRoute(goal, 0);
            goal.zeroSwapTile(size - 2, size - 1);
            checkRoute(goal, 1);
            checkRoute(sixMoveBoard(size), 6);

            int[] impossible = goal.twin().tileValues();
            if (Solver.isSolvable(impossible, size) || Solver.shortestMoves(impossible, size) != null)
                throw new IllegalStateException("Accepted an unreachable " + size + "x" + size + " board.");
        }

        StdRandom.setSeed(42L);
        for (int sample = 0; sample < 12; sample++)
            checkRoute(Board.createBoard(3), -1);

        for (int size = 4; size <= 5; size++) {
            int first = size == 4 ? 1 : 0;
            int last = size == 4 ? 74 : 99;
            String group = "puzzle" + size + "x" + size;
            for (int id = first; id <= last; id++) {
                String file = String.format(Locale.ROOT, "puzzles/%s/medium/%s_medium%02d.txt", group, group, id);
                checkRoute(new Board(file), -1);
            }
        }

        checkSearchCancellation();
        System.out.println("Verified shortest-path fixtures at all three sizes and replayed all 174 larger menu puzzles.");
    }

    /**
     * Walks around the lower-right corner of a solved board. Breadth-first
     * enumeration from the goal puts each fixture at depth six; its Manhattan
     * distance is only four, so IDA* must raise its initial search bound.
     *
     * @param size side length of the board, at least three
     * @return a solvable board six slides from the goal
     */
    static Board sixMoveBoard(int size) {

        Board board = Board.identity(size);
        int blank = size * size - 1;
        for (int step : new int[] {-size, -size, -1, size, 1, size}) {
            blank += step;
            if (!board.zeroSwapTile(blank / size, blank % size))
                throw new IllegalStateException("Invalid move in solver test fixture.");
        }
        return board;
    }

    /**
     * Independently checks each slide against the current blank, and the final
     * tile order against the goal. The search must preserve the supplied state.
     *
     * @param board starting configuration
     * @param expectedMoves exact shortest distance, or -1 to check only legality and the goal
     */
    private static void checkRoute(Board board, int expectedMoves) {

        int size = board.dimension();
        int[] tiles = board.tileValues();
        int[] route = Solver.shortestMoves(tiles, size);
        if (!Arrays.equals(tiles, board.tileValues()))
            throw new IllegalStateException("The search changed its caller's board.");
        if (route == null || (expectedMoves >= 0 && route.length != expectedMoves))
            throw new IllegalStateException("Wrong solution length for board:\n" + board);

        int blank = board.getZeroRow() * size + board.getZeroCol();
        for (int source : route) {
            if (source < 0 || source >= tiles.length
                    || Math.abs(source / size - blank / size) + Math.abs(source % size - blank % size) != 1)
                throw new IllegalStateException("Solution crossed a row boundary or skipped a tile.");
            tiles[blank] = tiles[source];
            tiles[source] = 0;
            blank = source;
        }
        for (int index = 0; index < tiles.length; index++) {
            if (tiles[index] != (index + 1) % tiles.length)
                throw new IllegalStateException("Solution did not reach the goal:\n" + board);
        }
    }

    /** Interrupts a long, solvable search and waits for its worker to acknowledge cancellation. */
    private static void checkSearchCancellation() throws InterruptedException {

        int[] reversed = new int[25];
        for (int index = 0; index < reversed.length; index++)
            reversed[index] = reversed.length - 1 - index;

        AtomicBoolean cancelled = new AtomicBoolean();
        Thread worker = Thread.ofPlatform().daemon().start(() -> {
            try {
                Solver.shortestMoves(reversed, 5);
            } catch (CancellationException e) {
                cancelled.set(true);
            }
        });
        try {
            worker.join(20);
            worker.interrupt();
            worker.join(2000);
            if (worker.isAlive() || !cancelled.get())
                throw new IllegalStateException("The in-progress search did not acknowledge cancellation.");
        } finally {
            worker.interrupt();
        }
    }
}
