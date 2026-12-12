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
    private static final long SLIDE_NANOS = TimeUnit.MILLISECONDS.toNanos(NumberDisplay.SLIDE_DURATION_MS);
    private static final long PAUSE_NANOS = TimeUnit.MILLISECONDS.toNanos(NumberDisplay.SOLVER_PAUSE_MS);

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
        checkFrameDeadlines();
        try (ImageCanvas canvas = newCanvas(); ImageCanvas reference = newCanvas()) {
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
            ImageIO.write(canvas.image(), "png", outputDirectory.resolve("number-slide.png").toFile());

            for (int size = 3; size <= 5; size++)
                checkPlayback(display, canvas, reference, size);
        }
        System.out.printf("Verified linear player and solver slides at a %d FPS target, %d ms per slide, %d ms viewing pause.%n",
                NumberDisplay.TARGET_FPS, NumberDisplay.SLIDE_DURATION_MS, NumberDisplay.SOLVER_PAUSE_MS);
    }

    /** Creates a windowless canvas with the interactive game's pixel dimensions and coordinate system. */
    private static ImageCanvas newCanvas() {
        return new ImageCanvas(NumberDisplay.CANVAS_WIDTH_PIXELS, NumberDisplay.CANVAS_HEIGHT_PIXELS,
                NumberDisplay.CANVAS_XSCALE, NumberDisplay.CANVAS_YSCALE);
    }

    /** Checks that drawing uses part of the frame budget and that a late render can continue immediately. */
    private static void checkFrameDeadlines() {

        long period = Math.round((double) TimeUnit.SECONDS.toNanos(1) / NumberDisplay.TARGET_FPS);
        long previous = 0;
        int intervals = (int) Math.round((double) SLIDE_NANOS / period);
        for (int frame = 0; frame < intervals; frame++) {
            long next = ThreadNumberGame.nextFrameDeadline(previous, previous + period / 3);
            if (next != previous + period)
                throw new IllegalStateException("Drawing time stretched the target frame interval.");
            previous = next;
        }
        long overdue = previous + period * 3 + period / 3;
        long next = ThreadNumberGame.nextFrameDeadline(previous, overdue);
        if (next != overdue || ThreadNumberGame.nextFrameDeadline(next, overdue + period / 3) != overdue + period)
            throw new IllegalStateException("A late frame stalled or accumulated missed frame deadlines.");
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
                new ThreadNumberGame(display).handleClick(x, y, 0);
                display.advanceAnimation(0);
                if (tile == null || !display.isSliding() || display.getTile(row, col) != tile
                        || display.getTile(row, fromCol) != null) {
                    throw new IllegalStateException("Number Slide did not move the clicked tile into the blank.");
                }
                display.advanceAnimation(SLIDE_NANOS);
                if (display.isSliding())
                    throw new IllegalStateException("The player's slide exceeded its duration.");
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
    private static void checkPlayback(NumberDisplay display, ImageCanvas canvas, ImageCanvas reference, int size)
            throws InterruptedException {

        Board board = SolverChecks.sixMoveBoard(size);
        board.zeroSwapTile(size - 1, size - 2);
        display.setBoard(board);
        ThreadNumberGame game = new ThreadNumberGame(display);
        double right = NumberDisplay.boardXMax - (NumberDisplay.boardXMax - NumberDisplay.boardXMin) / (2 * size);
        double bottom = NumberDisplay.boardYMin + (NumberDisplay.boardYMax - NumberDisplay.boardYMin) / (2 * size);
        game.handleClick(right, bottom, 0);
        if (!display.isSliding())
            throw new IllegalStateException("Could not make the player move before solving.");
        checkLinearSlide(display, board, canvas, reference, 0);
        int[] moving = board.tileValues();
        double cellWidth = (NumberDisplay.boardXMax - NumberDisplay.boardXMin) / size;
        game.handleClick(right - cellWidth, bottom, SLIDE_NANOS * 4 / 5);
        if (!display.isSliding() || !Arrays.equals(moving, board.tileValues()))
            throw new IllegalStateException("A second player click changed the board before the slide settled.");
        display.advanceAnimation(SLIDE_NANOS + NumberDisplay.FRAME_INTERVAL_NANOS);
        if (display.isSliding())
            throw new IllegalStateException("A late frame did not settle the player's slide.");
        checkBoardFrame(board, canvas, reference, 1.0);

        int[] start = board.tileValues();
        display.refresh();
        int[] solveFooter = footerPixels(canvas);
        game.handleClick(SOLVE_X, SOLVE_Y, 0);
        if (!display.isSolving())
            throw new IllegalStateException("The Solve Puzzle badge did not start a search.");
        int[] cancelFooter = footerPixels(canvas);
        checkButtonChange(display, canvas.image(), solveFooter, cancelFooter);
        if (!game.handleClick(18.4 / 25, 2.25 / 25, 0))
            throw new IllegalStateException("New Game did not leave the active solve.");
        display.advanceAnimation(PAUSE_NANOS + SLIDE_NANOS);
        if (display.isSolving() || !Arrays.equals(start, board.tileValues()))
            throw new IllegalStateException("Cancelling a search changed the displayed board.");

        try {
            long now = startFirstSlide(game, display, board);
            checkLinearSlide(display, board, canvas, reference, now);
            if (!Arrays.equals(cancelFooter, footerPixels(canvas)))
                throw new IllegalStateException("A solution slide changed the Cancel button or its surroundings.");

            int[] stopped = board.tileValues();
            game.handleClick(SOLVE_X, SOLVE_Y, now + SLIDE_NANOS * 4 / 5);
            display.advanceAnimation(now + PAUSE_NANOS + SLIDE_NANOS);
            if (display.isSolving() || !Arrays.equals(stopped, board.tileValues()))
                throw new IllegalStateException("Cancelled playback moved another tile.");
            if (!Arrays.equals(solveFooter, footerPixels(canvas)))
                throw new IllegalStateException("Cancelling playback did not restore the Solve button.");

            now = startFirstSlide(game, display, board);
            for (int move = 1; move <= 5; move++) {
                int[] current = board.tileValues();
                display.advanceAnimation(now + SLIDE_NANOS);
                if (display.isSliding())
                    throw new IllegalStateException("The solver's slide exceeded its duration.");
                if (PAUSE_NANOS > 0) {
                    display.advanceAnimation(now + SLIDE_NANOS + PAUSE_NANOS - 1);
                    if (!display.isSolving() || !Arrays.equals(current, board.tileValues()))
                        throw new IllegalStateException("Playback skipped a settled board's viewing pause.");
                }
                now += SLIDE_NANOS + PAUSE_NANOS;
                display.advanceAnimation(now);
                if (move < 5 && Arrays.equals(current, board.tileValues()))
                    throw new IllegalStateException("The next solution slide did not start.");
            }
            if (display.isSolving() || !display.isGoal())
                throw new IllegalStateException("Playback failed to solve the current board in five more slides.");
        } finally {
            display.cancelSolver();
        }
    }

    /** Samples unevenly spaced updates against the renderer's expected linear positions. */
    private static void checkLinearSlide(NumberDisplay display, Board board, ImageCanvas canvas,
                                         ImageCanvas reference, long start) {

        long[] offsets = { 0, SLIDE_NANOS / 7, SLIDE_NANOS / 2, SLIDE_NANOS * 4 / 5 };
        for (long offset : offsets) {
            display.advanceAnimation(start + offset);
            if (!display.isSliding())
                throw new IllegalStateException("The tile stopped before the end of its slide.");
            checkBoardFrame(board, canvas, reference, (double) offset / SLIDE_NANOS);
        }
    }

    /** Compares the board pixels alone, so the same check works with either footer button. */
    private static void checkBoardFrame(Board board, ImageCanvas canvas, ImageCanvas reference, double progress) {

        reference.picture(NumberDisplay.CANVAS_XSCALE / 2, NumberDisplay.CANVAS_YSCALE / 2, NumberDisplay.BACKGROUND_IMAGE);
        board.drawAnimated(reference, progress);
        reference.show();
        BufferedImage actual = canvas.image();
        int width = actual.getWidth();
        int height = (int) (actual.getHeight() * (1 - NumberDisplay.boardYMin / NumberDisplay.CANVAS_YSCALE));
        if (!Arrays.equals(actual.getRGB(0, 0, width, height, null, 0, width),
                reference.image().getRGB(0, 0, width, height, null, 0, width)))
            throw new IllegalStateException("The tile was not at its expected linear position: " + progress);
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
     * @return the time of that slide, in simulated nanoseconds
     */
    private static long startFirstSlide(ThreadNumberGame game, NumberDisplay display, Board board) throws InterruptedException {

        int[] start = board.tileValues();
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        game.handleClick(SOLVE_X, SOLVE_Y, 0);
        display.advanceAnimation(0);
        if (PAUSE_NANOS > 0) {
            display.advanceAnimation(PAUSE_NANOS - 1);
            if (!Arrays.equals(start, board.tileValues()))
                throw new IllegalStateException("Playback skipped the first board's viewing pause.");
        }

        for (long now = PAUSE_NANOS; display.isSolving() && System.nanoTime() < deadline; now += Math.max(1, PAUSE_NANOS)) {
            display.advanceAnimation(now);
            if (!Arrays.equals(start, board.tileValues()))
                return now;
            Thread.sleep(1);
        }
        throw new IllegalStateException("Timed out waiting for the solver to begin playback.");
    }

}
