package games.tetris;

import games.graphics.ImageCanvas;

import javax.imageio.ImageIO;
import java.awt.EventQueue;
import java.awt.GraphicsEnvironment;
import java.awt.event.KeyEvent;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Random;

/** Exercises the same DrawListener callbacks that receive input from the desktop window. */
public final class TetrisPreview {
    private TetrisPreview() {}

    public static void run(Path outputDirectory) throws IOException {
        if (!GraphicsEnvironment.isHeadless() || !EventQueue.isDispatchThread()) {
            throw new IllegalStateException("Run the Tetris preview on the headless event thread.");
        }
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
        }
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
