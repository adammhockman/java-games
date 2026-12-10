package games.numberslide;

import edu.princeton.cs.algs4.StdRandom;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Loads the bundled starting positions for each grid size on first use.
 * Each row records a previously measured shortest solution length followed
 * by the tile values in reading order. The game only needs to pick a row.
 */
final class PuzzleCorpus {

    private static final Map<Integer, PuzzleCorpus> loaded = new HashMap<>();
    private final Map<Difficulty, List<int[]>> boards = new EnumMap<>(Difficulty.class);

    /**
     * Reads the catalog from the classpath so the packaged game can run from any directory.
     *
     * @param size side length of the board
     */
    private PuzzleCorpus(int size) {

        for (Difficulty difficulty : Difficulty.values())
            boards.put(difficulty, new ArrayList<>());

        String path = "/puzzles/corpus/" + size + "x" + size + ".txt";
        InputStream input = PuzzleCorpus.class.getResourceAsStream(path);
        if (input == null)
            throw new IllegalStateException("Missing Number Slide corpus " + path);

        try (BufferedReader reader = new BufferedReader(new InputStreamReader(input, StandardCharsets.UTF_8))) {
            String line;
            int number = 0;
            while ((line = reader.readLine()) != null) {
                number++;
                line = line.strip();
                if (line.isEmpty() || line.startsWith("#"))
                    continue;
                try {
                    addBoard(line, size);
                } catch (IllegalArgumentException e) {
                    throw new IllegalStateException("Invalid puzzle in " + path + " at line " + number, e);
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Could not read " + path, e);
        }

        for (Difficulty difficulty : Difficulty.values()) {
            if (boards.get(difficulty).isEmpty())
                throw new IllegalStateException("Missing " + difficulty.label() + " puzzles in " + path);
        }
    }

    /**
     * Parses one nonempty catalog row and stores the arrangement in its difficulty group.
     *
     * @param line a move count followed by tile values
     * @param size side length of the expected layout
     */
    private void addBoard(String line, int size) {

        String[] fields = line.split("\\s+");
        if (fields.length != 1 + size * size)
            throw new IllegalArgumentException("Expected a move count and " + (size * size) + " tiles.");

        Difficulty difficulty = Difficulty.forMoves(Integer.parseInt(fields[0]));
        int[] tiles = new int[size * size];
        for (int i = 0; i < tiles.length; i++)
            tiles[i] = Integer.parseInt(fields[i + 1]);
        if (!Solver.isSolvable(tiles, size))
            throw new IllegalArgumentException("Board cannot reach the goal.");
        boards.get(difficulty).add(tiles);
    }

    /**
     * Uniformly selects a layout from the requested group and constructs a fresh playable board.
     *
     * @param size side length of the board
     * @param difficulty required solution-length group
     * @return a board whose moves cannot modify the stored starting layout
     */
    static synchronized Board choose(int size, Difficulty difficulty) {

        PuzzleCorpus corpus = loaded.computeIfAbsent(size, PuzzleCorpus::new);
        List<int[]> choices = corpus.boards.get(difficulty);
        int[] values = choices.get(StdRandom.uniformInt(choices.size()));

        Tile[][] tiles = new Tile[size][size];
        for (int i = 0; i < values.length; i++) {
            if (values[i] != 0)
                tiles[i / size][i % size] = new Tile(values[i], size);
        }
        return new Board(tiles);
    }
}
