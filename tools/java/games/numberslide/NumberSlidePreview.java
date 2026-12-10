package games.numberslide;

import edu.princeton.cs.algs4.StdRandom;
import games.graphics.ImageCanvas;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/** Drives the Number Slide menu and board with game coordinates on an in-memory canvas. */
public final class NumberSlidePreview {
    private static final int GRID_SIZE = 4;
    private static final double SOLVE_X = 3.4 / 25;
    private static final double SOLVE_Y = 2.4 / 25;

    private NumberSlidePreview() {}

    /**
     * Saves the menu and player-move previews, then exercises search and
     * playback on the same offscreen drawing surface.
     *
     * @param outputDirectory directory for the preview images
     * @throws IOException if a preview image cannot be written
     * @throws InterruptedException if the developer run is interrupted
     */
    public static void run(Path outputDirectory) throws IOException, InterruptedException {

        Map<String, Integer> corpus = SolverChecks.run();
        try (ImageCanvas canvas = new ImageCanvas(NumberDisplay.CANVAS_WIDTH_PIXELS,
                NumberDisplay.CANVAS_HEIGHT_PIXELS, NumberDisplay.CANVAS_XSCALE, NumberDisplay.CANVAS_YSCALE)) {
            NumberDisplay display = new NumberDisplay(canvas);
            display.drawNewGameMenu();
            ImageIO.write(canvas.image(), "png", outputDirectory.resolve("number-slide-menu.png").toFile());

            StdRandom.setSeed(42L);
            for (int size = 3; size <= 5; size++) {
                for (Difficulty difficulty : Difficulty.values())
                    chooseGame(display, size, difficulty, corpus);
            }
            chooseGame(display, GRID_SIZE, Difficulty.MEDIUM, corpus);
            display.refresh();
            slideTileIntoBlank(display);
            display.refreshAnimated();
            ImageIO.write(canvas.image(), "png", outputDirectory.resolve("number-slide.png").toFile());

            for (int size = 3; size <= 5; size++)
                checkPlayback(display, canvas, size);
        }
    }

    /**
     * Clicks the two choices and Play, then looks up the resulting on-screen
     * tiles in the independently verified corpus.
     */
    private static void chooseGame(NumberDisplay display, int size, Difficulty difficulty,
                                   Map<String, Integer> corpus) {

        double sizeX = 0.215 + (size - 3) * 0.225;
        double levelX = switch (difficulty) {
            case EASY -> 0.215;
            case MEDIUM -> 0.440;
            case HARD -> 0.665;
        };
        if (display.handleMenuClick(sizeX, 0.565) || display.handleMenuClick(levelX, 0.310))
            throw new IllegalStateException("A menu choice started the board before Play.");
        if (!display.handleMenuClick(0.440, 0.155))
            throw new IllegalStateException("Play did not start the selected board.");
        if (display.clickCol(NumberDisplay.boardXMax - 0.001) != size - 1)
            throw new IllegalStateException("Play opened the wrong board size.");

        int[] tiles = new int[size * size];
        for (int i = 0; i < tiles.length; i++) {
            Tile tile = display.getTile(i / size, i % size);
            if (tile != null)
                tiles[i] = tile.val();
        }
        SolverChecks.checkDifficulty(corpus, tiles, difficulty);
    }

    /** Clicks a tile beside the blank and checks the two affected board positions. */
    private static void slideTileIntoBlank(NumberDisplay display) {
        for (int row = 0; row < GRID_SIZE; row++) {
            for (int col = 0; col < GRID_SIZE; col++) {
                if (display.getTile(row, col) != null) continue;

                int fromCol = col == 0 ? 1 : col - 1;
                Tile tile = display.getTile(row, fromCol);
                double cellWidth = (NumberDisplay.boardXMax - NumberDisplay.boardXMin) / GRID_SIZE;
                double cellHeight = (NumberDisplay.boardYMax - NumberDisplay.boardYMin) / GRID_SIZE;
                double x = NumberDisplay.boardXMin + (fromCol + 0.5) * cellWidth;
                double y = NumberDisplay.boardYMax - (row + 0.5) * cellHeight;
                if (tile == null || !display.moveTileAt(x, y) || display.getTile(row, col) != tile
                        || display.getTile(row, fromCol) != null) {
                    throw new IllegalStateException("Number Slide did not move the clicked tile into the blank.");
                }
                return;
            }
        }
        throw new IllegalStateException("Number Slide's 4x4 puzzle is missing its blank.");
    }

    /**
     * Cancels a solve before its first frame and midway through its first slide.
     * Resumes from the displayed position and watches the five remaining moves
     * using the game loop's clock rather than sleeping through each viewing pause.
     */
    private static void checkPlayback(NumberDisplay display, ImageCanvas canvas, int size) throws InterruptedException {

        Board board = SolverChecks.sixMoveBoard(size);
        board.zeroSwapTile(size - 1, size - 2);
        display.setBoard(board);
        ThreadNumberGame game = new ThreadNumberGame(display);
        double right = NumberDisplay.boardXMax - (NumberDisplay.boardXMax - NumberDisplay.boardXMin) / (2 * size);
        double bottom = NumberDisplay.boardYMin + (NumberDisplay.boardYMax - NumberDisplay.boardYMin) / (2 * size);
        if (!display.moveTileAt(right, bottom))
            throw new IllegalStateException("Could not make the player move before solving.");

        int[] start = board.tileValues();
        display.refresh();
        int[] solveFooter = footerPixels(canvas);
        game.handleClick(SOLVE_X, SOLVE_Y);
        if (!display.isSolving())
            throw new IllegalStateException("The Solve Puzzle badge did not start a search.");
        int[] cancelFooter = footerPixels(canvas);
        checkButtonChange(display, canvas.image(), solveFooter, cancelFooter);
        if (!game.handleClick(18.4 / 25, 2.25 / 25))
            throw new IllegalStateException("New Game did not leave the active solve.");
        display.advanceSolver(1000);
        if (display.isSolving() || !Arrays.equals(start, board.tileValues()))
            throw new IllegalStateException("Cancelling a search changed the displayed board.");

        try {
            long now = startFirstSlide(game, display, board);
            int[] firstFrame = pixels(canvas);
            display.advanceSolver(now + 75);
            if (Arrays.equals(firstFrame, pixels(canvas)))
                throw new IllegalStateException("The tile did not animate between its two positions.");
            if (!Arrays.equals(cancelFooter, footerPixels(canvas)))
                throw new IllegalStateException("A solution slide changed the Cancel button or its surroundings.");

            int[] stopped = board.tileValues();
            game.handleClick(SOLVE_X, SOLVE_Y);
            display.advanceSolver(now + 1000);
            if (display.isSolving() || !Arrays.equals(stopped, board.tileValues()))
                throw new IllegalStateException("Cancelled playback moved another tile.");
            if (!Arrays.equals(solveFooter, footerPixels(canvas)))
                throw new IllegalStateException("Cancelling playback did not restore the Solve button.");

            now = startFirstSlide(game, display, board);
            for (int move = 1; move <= 5; move++) {
                int[] current = board.tileValues();
                display.advanceSolver(now + 150);
                display.advanceSolver(now + 649);
                if (!display.isSolving() || !Arrays.equals(current, board.tileValues()))
                    throw new IllegalStateException("Playback skipped the 500 ms viewing pause.");
                now += 650;
                display.advanceSolver(now);
                if (move < 5 && Arrays.equals(current, board.tileValues()))
                    throw new IllegalStateException("The next solution slide did not start.");
            }
            if (display.isSolving() || !display.isGoal())
                throw new IllegalStateException("Playback failed to solve the current board in five more slides.");
        } finally {
            display.cancelSolver();
        }
    }

    /** Copies the entire footer below the board, including both buttons and the artwork between them. */
    private static int[] footerPixels(ImageCanvas canvas) {

        BufferedImage image = canvas.image();
        int height = (int) (image.getHeight() * NumberDisplay.boardYMin / NumberDisplay.CANVAS_YSCALE);
        return image.getRGB(0, image.getHeight() - height, image.getWidth(), height, null, 0, image.getWidth());
    }

    /** Checks that starting a solve visibly changes the button and preserves every footer pixel outside it. */
    private static void checkButtonChange(NumberDisplay display, BufferedImage image, int[] idle, int[] active) {

        if (Arrays.equals(idle, active))
            throw new IllegalStateException("The Solve button did not change when the search started.");

        int width = image.getWidth();
        int footerHeight = idle.length / width;
        for (int pixel = 0; pixel < idle.length; pixel++) {
            if (idle[pixel] == active[pixel])
                continue;
            double x = (pixel % width + 0.5) * NumberDisplay.CANVAS_XSCALE / width;
            double y = (footerHeight - pixel / width - 0.5) * NumberDisplay.CANVAS_YSCALE / image.getHeight();
            if (!display.clickSolutionBadge(x, y))
                throw new IllegalStateException("The solver painted outside its button at (" + x + ", " + y + ").");
        }
    }

    /**
     * Runs the background solver until the first slide starts on the game clock.
     *
     * @return the time of that slide, in simulated milliseconds
     */
    private static long startFirstSlide(ThreadNumberGame game, NumberDisplay display, Board board) throws InterruptedException {

        int[] start = board.tileValues();
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        game.handleClick(SOLVE_X, SOLVE_Y);
        display.advanceSolver(0);
        display.advanceSolver(499);
        if (!Arrays.equals(start, board.tileValues()))
            throw new IllegalStateException("Playback skipped the first board's viewing pause.");

        for (long now = 500; display.isSolving() && System.nanoTime() < deadline; now += 500) {
            display.advanceSolver(now);
            if (!Arrays.equals(start, board.tileValues()))
                return now;
            Thread.sleep(1);
        }
        throw new IllegalStateException("Timed out waiting for the solver to begin playback.");
    }

    /** Captures a frame so later drawing on the shared canvas cannot change it. */
    private static int[] pixels(ImageCanvas canvas) {

        BufferedImage image = canvas.image();
        return image.getRGB(0, 0, image.getWidth(), image.getHeight(), null, 0, image.getWidth());
    }
}
