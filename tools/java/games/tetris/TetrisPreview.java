package games.tetris;

import games.graphics.ImageCanvas;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.EventQueue;
import java.awt.GraphicsEnvironment;
import java.awt.event.KeyEvent;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;

/** Exercises the same DrawListener callbacks that receive input from the desktop window. */
public final class TetrisPreview {
    private TetrisPreview() {}

    public static void run(Path outputDirectory) throws IOException {
        if (!GraphicsEnvironment.isHeadless() || !EventQueue.isDispatchThread()) {
            throw new IllegalStateException("Run the Tetris preview on the headless event thread.");
        }
        checkLookahead();
        checkLineClear();
        checkSeededRound();
        try (ImageCanvas canvas = new ImageCanvas(TetrisDisplay.CANVAS_WIDTH_PIXELS,
                TetrisDisplay.CANVAS_HEIGHT_PIXELS, 1, 1)) {
            TetrisDisplay display = new TetrisDisplay(20, 10, () -> canvas, new Random(0));
            TetrisGame game = new TetrisGame(display, () -> {
                throw new IllegalStateException("The preview unexpectedly selected Quit.");
            });
            try {
                ImageIO.write(canvas.image(), "png", outputDirectory.resolve("tetris-menu.png").toFile());
                int[] menu = pixels(canvas);
                game.mousePressed(0.5, 0.5);
                requireChange(menu, canvas, "starting a round");

                int[] beforeMove = pixels(canvas);
                tap(game, KeyEvent.VK_LEFT);
                requireChange(beforeMove, canvas, "moving left");
                int[] beforeRotate = pixels(canvas);
                tap(game, KeyEvent.VK_SPACE);
                requireChange(beforeRotate, canvas, "rotating");

                // Ten presses reach the left wall from any column on this board.
                for (int i = 0; i < 10; i++) tap(game, KeyEvent.VK_LEFT);
                int[] atWall = pixels(canvas);
                tap(game, KeyEvent.VK_LEFT);
                if (!Arrays.equals(atWall, pixels(canvas))) {
                    throw new IllegalStateException("Left input crossed the wall.");
                }
                tap(game, KeyEvent.VK_RIGHT);
                requireChange(atWall, canvas, "moving away from the wall");
                for (int i = 0; i < 5; i++) tap(game, KeyEvent.VK_DOWN);
                ImageIO.write(canvas.image(), "png", outputDirectory.resolve("tetris.png").toFile());
            } finally {
                // Release both gravity and held-key timers before yielding the event thread.
                game.stopRound();
            }
            checkAutoPlay(canvas, outputDirectory);
            checkNextPiecePreviews(display, canvas.image());
        }
    }

    /** Compares the colored cells in each visible preview against the piece that actually spawns. */
    private static void checkNextPiecePreviews(TetrisDisplay display, BufferedImage frame) {
        Set<Character> checked = new HashSet<>();
        for (int round = 0; round < 100 && checked.size() < 7; round++) {
            display.createNewGame();
            TetrisPiece queued = display.snapshotForAutoPlay().preview();
            if (!checked.add(queued.getPieceType())) continue;
            display.refresh();
            int[] drawn = new int[4];
            int count = 0;
            for (int row = 0; row < TetrisDisplay.MINI_GRID_SIZE; row++) {
                for (int col = 0; col < TetrisDisplay.MINI_GRID_SIZE; col++) {
                    double x = TetrisDisplay.miniGridXMin + (col + 0.5) * TetrisDisplay.MINI_GRID_SQUARE_SIZE;
                    double y = TetrisDisplay.miniGridYMax - (row + 0.5) * TetrisDisplay.MINI_GRID_SQUARE_SIZE;
                    int pixel = frame.getRGB((int) (frame.getWidth() * x), (int) (frame.getHeight() * (1 - y)));
                    if (pixel == queued.getPieceColor().getRGB()) {
                        if (count == drawn.length) throw new IllegalStateException("Extra cell in the Tetris preview.");
                        drawn[count++] = row * queued.getBoardWidth() + col;
                    }
                }
            }
            if (count != drawn.length) throw new IllegalStateException("Missing cell in the Tetris preview.");
            display.dropPiece();
            if (!display.generatePiece()) throw new IllegalStateException("Could not spawn the previewed piece.");
            int[] spawned = activeCells(display);
            if (!translated(spawned, drawn, drawn[0] - spawned[0])) {
                throw new IllegalStateException("The visible preview differs from the spawned " + queued.getPieceType());
            }
        }
        if (checked.size() != 7) throw new IllegalStateException("Did not see all seven Tetris previews.");
    }

    /** A mirrored preview breaks the tie between two landings of the same T on an empty board. */
    private static void checkLookahead() {
        boolean[][] empty = new boolean[20][10];
        TetrisPiece current = new TetrisPiece('T', Color.WHITE, 20, 10);
        current.down();
        TetrisPiece s = new TetrisPiece('S', Color.WHITE, 20, 10);
        TetrisPiece z = new TetrisPiece('Z', Color.WHITE, 20, 10);
        var withS = TetrisAutoPlayer.plan(new TetrisAutoPlayer.Snapshot(empty, current, s));
        var withZ = TetrisAutoPlayer.plan(new TetrisAutoPlayer.Snapshot(empty, current, z));
        if (withS.getFirst() != TetrisAutoPlayer.Move.RIGHT || withZ.getFirst() != TetrisAutoPlayer.Move.LEFT) {
            throw new IllegalStateException("The T did not steer toward the better side for its visible preview.");
        }
    }

    /** Clearing a bottom line moves occupied cells in the spawn rows down exactly once. */
    private static void checkLineClear() {
        boolean[][] cells = new boolean[6][6];
        cells[0][3] = true;
        cells[1][2] = true;
        cells[5][0] = cells[5][1] = true;
        TetrisPiece bar = new TetrisPiece('I', Color.WHITE, 6, 6, new int[]{32, 33, 34, 35}, 32);
        if (TetrisBoard.lockPiece(cells, null, bar) != 1 || !cells[1][3] || !cells[2][2]
                || cells[0][3] || cells[1][2] || cells[5][0]) {
            throw new IllegalStateException("The line clear did not compact the full board correctly.");
        }
    }

    /** Replays each planned action through the board's ordinary collision and locking rules. */
    private static void checkSeededRound() {
        TetrisBoard board = new TetrisBoard(20, 10, new Random(0));
        for (int spawned = 0; spawned < 40; spawned++) {
            if (!board.generatePiece() || !board.down()) {
                throw new IllegalStateException("Auto play topped out on the seeded opening.");
            }
            var route = TetrisAutoPlayer.plan(board.snapshotForAutoPlay());
            if (route.isEmpty() || route.getLast() != TetrisAutoPlayer.Move.DROP) {
                throw new IllegalStateException("The route omitted its final hard drop.");
            }
            for (TetrisAutoPlayer.Move move : route) {
                boolean legal = switch (move) {
                    case LEFT -> board.left();
                    case RIGHT -> board.right();
                    case ROTATE -> board.rotate();
                    case DOWN -> board.down();
                    case DROP -> {
                        while (board.down()) { /* Hard drop to the resting position. */ }
                        yield true;
                    }
                };
                if (!legal) throw new IllegalStateException("A planned input was blocked: " + move);
            }
        }
        if (board.score() == 0) throw new IllegalStateException("Auto play never cleared a line.");
    }

    /** Exercises the real button and timer callbacks with explicit control over when planning finishes. */
    private static void checkAutoPlay(ImageCanvas canvas, Path outputDirectory) throws IOException {

        ArrayDeque<Runnable> searches = new ArrayDeque<>();
        TetrisDisplay display = new TetrisDisplay(20, 10, () -> canvas, new Random(0));
        TetrisGame game = new TetrisGame(display, () -> {}, searches::addLast);
        try {
            // Start straight from the menu. Gravity and input must still work while planning takes time.
            clickAutoPlay(game);
            int[] beforeGravity = activeCells(display);
            tap(game, KeyEvent.VK_RIGHT);
            game.advanceAutoPlay();
            if (!Arrays.equals(beforeGravity, activeCells(display))) {
                throw new IllegalStateException("A manual or pending auto action moved the piece.");
            }
            game.fall();
            if (!translated(beforeGravity, activeCells(display), 10)) {
                throw new IllegalStateException("Gravity paused while the auto player was thinking.");
            }

            // Execute plans at one action per tick. Gravity still owns spawning and clears the old route.
            boolean shifted = false, rotated = false, dropped = false;
            for (int piece = 0; piece < 5 && !(shifted && rotated && dropped); piece++) {
                while (!searches.isEmpty()) searches.removeFirst().run();
                for (int tick = 0; tick < 50; tick++) {
                    int[] before = activeCells(display);
                    game.advanceAutoPlay();
                    int[] after = activeCells(display);
                    if (Arrays.equals(before, after)) break;
                    if (translated(before, after, 1) || translated(before, after, -1)) shifted = true;
                    else if (after[0] - before[0] > 10 && translated(before, after, after[0] - before[0])) dropped = true;
                    else if (!translated(before, after, 10)) rotated = true;
                }
                game.fall();
            }
            if (!(shifted && rotated && dropped)) {
                throw new IllegalStateException("Auto play did not visibly steer, rotate and hard-drop the seeded pieces.");
            }
            ImageIO.write(canvas.image(), "png", outputDirectory.resolve("tetris-auto-play.png").toFile());

            // Stop just after a spawn, then finish any old worker and deliver a queued auto tick.
            clickAutoPlay(game);
            int[] stopped = activeCells(display);
            while (!searches.isEmpty()) searches.removeFirst().run();
            game.advanceAutoPlay();
            if (!Arrays.equals(stopped, activeCells(display))) {
                throw new IllegalStateException("A cancelled search moved a piece after stopping.");
            }
            tap(game, KeyEvent.VK_LEFT);
            if (!translated(stopped, activeCells(display), -1)) {
                throw new IllegalStateException("Stopping auto play did not return control to the player.");
            }
        } finally {
            game.stopRound();
        }
    }

    private static void clickAutoPlay(TetrisGame game) {
        game.mousePressed(TetrisDisplay.AUTO_PLAY_X, TetrisDisplay.AUTO_PLAY_Y);
    }

    /** Sorted cells let the preview distinguish translation from rotation for any tetromino. */
    private static int[] activeCells(TetrisDisplay display) {
        int[] cells = display.snapshotForAutoPlay().active().getCoordinates();
        Arrays.sort(cells);
        return cells;
    }

    private static boolean translated(int[] before, int[] after, int offset) {
        for (int i = 0; i < before.length; i++) {
            if (after[i] != before[i] + offset) return false;
        }
        return true;
    }

    private static void tap(TetrisGame game, int key) {
        game.keyPressed(key);
        game.keyReleased(key);
    }

    private static int[] pixels(ImageCanvas canvas) {
        BufferedImage image = canvas.image();
        return image.getRGB(0, 0, image.getWidth(), image.getHeight(), null, 0, image.getWidth());
    }

    private static void requireChange(int[] before, ImageCanvas canvas, String action) {
        if (Arrays.equals(before, pixels(canvas))) {
            throw new IllegalStateException("The Tetris frame did not change after " + action + ".");
        }
    }
}
