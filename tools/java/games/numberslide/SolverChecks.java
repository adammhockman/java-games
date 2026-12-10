package games.numberslide;

import edu.princeton.cs.algs4.StdRandom;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CancellationException;
import java.util.concurrent.atomic.AtomicBoolean;

/** Checks shortest solutions, solvability, and cancellation without drawing any windows. */
final class SolverChecks {

    private SolverChecks() {}

    /**
     * Replays the routes returned by the production search. The shallow boards
     * have independently known distances. Every board offered by the new game
     * menu must have a unique layout and its advertised shortest distance.
     *
     * @return tile arrangements and verified move counts for the menu checks
     * @throws IOException if a packaged corpus cannot be read
     * @throws InterruptedException if the developer run is interrupted
     */
    static Map<String, Integer> run() throws IOException, InterruptedException {

        Map<String, Integer> corpus = new HashMap<>();
        for (int size = 3; size <= 5; size++) {
            Board goal = Board.identity(size);
            checkRoute(goal, 0);
            goal.zeroSwapTile(size - 2, size - 1);
            checkRoute(goal, 1);
            checkRoute(sixMoveBoard(size), 6);

            int[] impossible = goal.twin().tileValues();
            if (Solver.isSolvable(impossible, size) || Solver.shortestMoves(impossible, size) != null)
                throw new IllegalStateException("Accepted an unreachable " + size + "x" + size + " board.");

            checkCorpus(size, corpus);
        }

        StdRandom.setSeed(42L);
        for (int sample = 0; sample < 12; sample++)
            checkRoute(Board.createBoard(3), -1);

        checkSearchCancellation();
        System.out.println("Verified shortest solutions for " + corpus.size() + " distinct menu boards.");
        return corpus;
    }

    /**
     * Reads the shipped resource independently of the game's selection code,
     * then solves and replays every row to check its recorded distance.
     */
    private static void checkCorpus(int size, Map<String, Integer> corpus) throws IOException {

        String resource = "/puzzles/corpus/" + size + "x" + size + ".txt";
        InputStream stream = SolverChecks.class.getResourceAsStream(resource);
        if (stream == null)
            throw new IllegalStateException("Missing playable corpus: " + resource);

        int[] counts = new int[Difficulty.values().length];
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            String line;
            int lineNumber = 0;
            while ((line = reader.readLine()) != null) {
                lineNumber++;
                line = line.strip();
                if (line.isEmpty() || line.startsWith("#"))
                    continue;

                String[] fields = line.split("\\s+");
                if (fields.length != size * size + 1)
                    throw new IllegalStateException("Wrong number of tiles in " + resource + " at line " + lineNumber);
                int moves = Integer.parseInt(fields[0]);
                int[] tiles = new int[size * size];
                for (int i = 0; i < tiles.length; i++)
                    tiles[i] = Integer.parseInt(fields[i + 1]);
                if (moves <= 0 || corpus.putIfAbsent(Arrays.toString(tiles), moves) != null)
                    throw new IllegalStateException("Invalid distance or duplicate in " + resource + " at line " + lineNumber);
                checkRoute(tiles, size, moves);
                counts[Difficulty.forMoves(moves).ordinal()]++;
            }
        }

        StdRandom.setSeed(42L);
        for (Difficulty difficulty : Difficulty.values()) {
            if (counts[difficulty.ordinal()] == 0)
                throw new IllegalStateException("No playable " + difficulty + " boards for size " + size);

            int[] first = Board.createBoard(size, difficulty).tileValues();
            checkDifficulty(corpus, first, difficulty);
            boolean varied = false;
            for (int draw = 0; draw < 32; draw++) {
                int[] selected = Board.createBoard(size, difficulty).tileValues();
                checkDifficulty(corpus, selected, difficulty);
                if (!Arrays.equals(first, selected))
                    varied = true;
            }
            if (counts[difficulty.ordinal()] > 1 && !varied)
                throw new IllegalStateException("The menu repeatedly returned the same " + difficulty + " board.");
        }
    }

    /** Checks a selected layout against both the distributed corpus and the menu's difficulty bands. */
    static void checkDifficulty(Map<String, Integer> corpus, int[] tiles, Difficulty difficulty) {

        Integer moves = corpus.get(Arrays.toString(tiles));
        if (moves == null)
            throw new IllegalStateException("Selected board did not come from the packaged corpus.");
        boolean inRange = switch (difficulty) {
            case EASY -> moves >= 1 && moves <= 12;
            case MEDIUM -> moves >= 13 && moves <= 24;
            case HARD -> moves >= 25;
        };
        if (!inRange)
            throw new IllegalStateException("Selected " + difficulty + " board takes " + moves + " moves.");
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

        checkRoute(board.tileValues(), board.dimension(), expectedMoves);
    }

    /** Solves the row-major input, independently validating the route and goal. */
    private static void checkRoute(int[] tiles, int size, int expectedMoves) {

        int[] replay = tiles.clone();
        int[] route = Solver.shortestMoves(tiles, size);
        if (!Arrays.equals(tiles, replay))
            throw new IllegalStateException("The search changed its caller's board.");
        if (route == null || (expectedMoves >= 0 && route.length != expectedMoves))
            throw new IllegalStateException("Wrong solution length for board " + Arrays.toString(tiles));

        int blank = 0;
        while (replay[blank] != 0)
            blank++;
        for (int source : route) {
            if (source < 0 || source >= replay.length
                    || Math.abs(source / size - blank / size) + Math.abs(source % size - blank % size) != 1)
                throw new IllegalStateException("Solution crossed a row boundary or skipped a tile.");
            replay[blank] = replay[source];
            replay[source] = 0;
            blank = source;
        }
        for (int index = 0; index < replay.length; index++) {
            if (replay[index] != (index + 1) % replay.length)
                throw new IllegalStateException("Solution did not reach the goal from " + Arrays.toString(tiles));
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
