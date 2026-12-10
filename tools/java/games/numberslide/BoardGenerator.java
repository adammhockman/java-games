package games.numberslide;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.StringJoiner;
import java.util.stream.Stream;

/**
 * Builds one size of Number Slide boards offline. Each output line contains the
 * shortest solution length followed by the tiles in row-major order. Zero is the
 * blank. The game can select a difficulty without running a search at startup.
 */
public final class BoardGenerator {

    private static final String USAGE = """
            generateCorpus --args="--size 4 --count 100 --seed 42 --output build/corpus/4x4.txt"
                --size       Number of rows and columns (3, 4, or 5; default 4).
                --count      Minimum number of distinct boards per difficulty (default 100).
                --seed       Seed for reproducible random walks (default 42).
                --output     File to replace after grading (default build/corpus/<size>x<size>.txt).
                --originals  Optional directory of original puzzle .txt files to include recursively.
                             Every solvable, non-goal layout of the selected size is retained once.
                --help       Show these options.
            """;

    private final int size;
    private final Random random;
    private final Map<String, Integer> boards = new LinkedHashMap<>();
    private final int[] counts = new int[Difficulty.values().length];

    /** Starts a reproducible batch for a single board size. */
    private BoardGenerator(int size, long seed) {

        this.size = size;
        this.random = new Random(seed);
    }

    /**
     * Imports optional originals, generates any missing boards, then replaces
     * the destination in one operation. Use {@code --help} for the options.
     *
     * @param args command-line options and their values
     * @throws IOException if reading the originals or writing the corpus fails
     */
    public static void main(String[] args) throws IOException {

        if (args.length == 1 && args[0].equals("--help")) {
            System.out.print(USAGE);
            return;
        }
        Set<String> names = Set.of("--size", "--seed", "--count", "--output", "--originals");
        Map<String, String> options = new HashMap<>();
        for (int i = 0; i < args.length; i += 2) {
            String name = args[i];
            if (!names.contains(name) || i + 1 == args.length || args[i + 1].startsWith("--"))
                throw new IllegalArgumentException("Expected an option and value at " + name + "\n" + USAGE);
            if (options.put(name, args[i + 1]) != null)
                throw new IllegalArgumentException("Duplicate option " + name);
        }

        int size = Integer.parseInt(options.getOrDefault("--size", "4"));
        int count = Integer.parseInt(options.getOrDefault("--count", "100"));
        long seed = Long.parseLong(options.getOrDefault("--seed", "42"));
        if (size < 3 || size > 5 || count < 1)
            throw new IllegalArgumentException("--size must be 3, 4, or 5 and --count must be positive.");

        String defaultPath = "build/corpus/" + size + "x" + size + ".txt";
        Path output = Path.of(options.getOrDefault("--output", defaultPath)).toAbsolutePath().normalize();
        BoardGenerator generator = new BoardGenerator(size, seed);
        if (options.containsKey("--originals"))
            generator.importOriginals(Path.of(options.get("--originals")), output);
        for (Difficulty difficulty : Difficulty.values())
            generator.fill(difficulty, count);
        generator.write(output);
        System.out.printf("Wrote %d unique %dx%d boards to %s (seed %d).%n",
                generator.boards.size(), size, size, output, seed);
    }

    /**
     * Regrades the original one-puzzle-per-file format in stable filename order.
     * A file's first number is its size. Solved, unreachable, duplicate, and
     * other-size positions are skipped.
     *
     * @param directory tree of original puzzle files
     * @param output absolute output path to omit if it already exists among the inputs
     * @throws IOException if a selected puzzle cannot be read or is malformed
     */
    private void importOriginals(Path directory, Path output) throws IOException {

        if (!Files.isDirectory(directory))
            throw new IOException("Original puzzle directory does not exist: " + directory);
        try (Stream<Path> paths = Files.walk(directory)) {
            List<Path> files = paths.filter(Files::isRegularFile)
                    .filter(path -> path.toString().endsWith(".txt"))
                    .filter(path -> !path.toAbsolutePath().normalize().equals(output))
                    .sorted().toList();
            for (Path file : files) {
                String[] entries = Files.readString(file).strip().split("\\s+");
                try {
                    if (Integer.parseInt(entries[0]) != size)
                        continue;
                    if (entries.length != size * size + 1)
                        throw new IllegalArgumentException("Expected " + (size * size) + " tiles.");
                    int[] tiles = new int[size * size];
                    for (int square = 0; square < tiles.length; square++)
                        tiles[square] = Integer.parseInt(entries[square + 1]);
                    add(tiles, null);
                } catch (IllegalArgumentException e) {
                    throw new IOException("Invalid puzzle in " + file + ": " + e.getMessage(), e);
                }
            }
        }
        System.out.printf("Imported %d unique solvable positions from %s.%n", boards.size(), directory);
    }

    /**
     * Fills a difficulty up to its requested minimum without discarding imported boards.
     *
     * @param difficulty group to fill
     * @param minimum requested count in the group
     */
    private void fill(Difficulty difficulty, int minimum) {

        int misses = 0;
        while (counts[difficulty.ordinal()] < minimum) {
            if (add(walk(difficulty), difficulty)) {
                misses = 0;
            } else if (++misses == 5000) {
                throw new IllegalArgumentException("Unable to find another distinct " + difficulty
                        + " board in 5000 attempts. Found " + counts[difficulty.ordinal()]
                        + " for this size. Try a smaller --count.");
            }
        }
        System.out.printf("%s: %d positions.%n", difficulty, counts[difficulty.ordinal()]);
    }

    /**
     * Grades a candidate with the game's shortest-path solver. The layout
     * itself is the uniqueness key, independent of its filename or shuffle.
     *
     * @param tiles candidate layout
     * @param wanted target difficulty, or null to accept every playable difficulty
     * @return true when the corpus gains a new board
     */
    private boolean add(int[] tiles, Difficulty wanted) {

        StringJoiner row = new StringJoiner(" ");
        for (int tile : tiles)
            row.add(Integer.toString(tile));
        String layout = row.toString();
        if (boards.containsKey(layout))
            return false;

        int[] moves = Solver.shortestMoves(tiles, size);
        if (moves == null || moves.length == 0)
            return false;
        Difficulty difficulty = Difficulty.forMoves(moves.length);
        if (wanted != null && difficulty != wanted)
            return false;
        boards.put(layout, moves.length);
        counts[difficulty.ordinal()]++;
        return true;
    }

    /**
     * Scrambles the goal with legal slides, excluding the immediately preceding
     * blank square. Walk length steers sampling toward the desired difficulty.
     * Only the measured solution length decides which boards qualify.
     *
     * @param difficulty target for choosing a walk length
     * @return scrambled tiles in row-major order
     */
    private int[] walk(Difficulty difficulty) {

        int steps = switch (difficulty) {
            case EASY -> random.nextInt(1, 13);
            case MEDIUM -> random.nextInt(14, 29);
            case HARD -> random.nextInt(27, size == 3 ? 70 : 37);
        };
        int[] tiles = new int[size * size];
        int blank = tiles.length - 1;
        for (int i = 0; i < blank; i++)
            tiles[i] = i + 1;
        int previous = -1;
        int[] neighbors = new int[4];
        for (int step = 0; step < steps; step++) {
            int count = 0;
            if (blank >= size && blank - size != previous)
                neighbors[count++] = blank - size;
            if (blank + size < tiles.length && blank + size != previous)
                neighbors[count++] = blank + size;
            if (blank % size > 0 && blank - 1 != previous)
                neighbors[count++] = blank - 1;
            if (blank % size < size - 1 && blank + 1 != previous)
                neighbors[count++] = blank + 1;
            int source = neighbors[random.nextInt(count)];
            tiles[blank] = tiles[source];
            tiles[source] = 0;
            previous = blank;
            blank = source;
        }
        return tiles;
    }

    /**
     * Publishes the complete corpus with repeatable line order and LF line endings.
     *
     * @param output absolute destination path
     * @throws IOException if the complete corpus cannot be written or atomically installed
     */
    private void write(Path output) throws IOException {

        Files.createDirectories(output.getParent());
        Path temp = Files.createTempFile(output.getParent(), ".number-slide-", ".tmp");
        try {
            try (BufferedWriter writer = Files.newBufferedWriter(temp)) {
                for (Map.Entry<String, Integer> entry : boards.entrySet()) {
                    writer.write(entry.getValue() + " " + entry.getKey());
                    writer.write('\n');
                }
            }
            Files.move(temp, output, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temp);
        }
    }
}
