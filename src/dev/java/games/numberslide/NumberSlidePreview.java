package games.numberslide;

import edu.princeton.cs.algs4.StdRandom;
import games.graphics.ImageCanvas;

import javax.imageio.ImageIO;
import java.io.IOException;
import java.nio.file.Path;

/** Drives the Number Slide menu and board with game coordinates on an in-memory canvas. */
public final class NumberSlidePreview {
    private static final int GRID_SIZE = 4;

    private NumberSlidePreview() {}

    public static void run(Path outputDirectory) throws IOException {
        try (ImageCanvas canvas = new ImageCanvas(NumberDisplay.CANVAS_WIDTH_PIXELS,
                NumberDisplay.CANVAS_HEIGHT_PIXELS, NumberDisplay.CANVAS_XSCALE, NumberDisplay.CANVAS_YSCALE)) {
            NumberDisplay display = new NumberDisplay(canvas);
            display.drawNewGameMenu();
            ImageIO.write(canvas.image(), "png", outputDirectory.resolve("number-slide-menu.png").toFile());

            // Pick the same bundled 4x4 puzzle in each unattended JVM.
            StdRandom.setSeed(42L);
            if (!display.selectGridAt(11.0 / 25, 7.5 / 25)) {
                throw new IllegalStateException("Number Slide did not accept a click on the 4x4 menu option.");
            }
            display.refresh();
            slideTileIntoBlank(display);
            display.refreshAnimated();
            ImageIO.write(canvas.image(), "png", outputDirectory.resolve("number-slide.png").toFile());
        }
    }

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
}
