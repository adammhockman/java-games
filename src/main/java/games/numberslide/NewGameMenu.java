package games.numberslide;

import games.graphics.GameCanvas;

import java.awt.Color;
import java.awt.Font;

/** Draws the puzzle setup screen and remembers the player's choices between games. */
final class NewGameMenu {

    private static final double CENTER = NumberDisplay.CANVAS_XSCALE / 2;
    private static final double COLUMN_GAP = 0.225;
    private static final double CHOICE_HALF_WIDTH = 0.101;
    private static final double SIZE_Y = 0.565;
    private static final double SIZE_HALF_HEIGHT = 0.092;
    private static final double DIFFICULTY_Y = 0.310;
    private static final double DIFFICULTY_HALF_HEIGHT = 0.046;
    private static final double PLAY_Y = 0.155;
    private static final double PLAY_HALF_WIDTH = 0.159;
    private static final double PLAY_HALF_HEIGHT = 0.0375;

    private static final Color PANEL = new Color(23, 26, 24, 244);
    private static final Color BRONZE = new Color(132, 112, 76);
    private static final Color GOLD = new Color(239, 197, 121);
    private static final Color IVORY = new Color(250, 238, 209);
    private static final Color CARD = new Color(42, 46, 41);
    private static final Color SELECTED_CARD = new Color(88, 70, 42);

    private static final Font TITLE_FONT = new Font(Font.SERIF, Font.BOLD, 55);
    private static final Font SECTION_FONT = new Font(Font.SANS_SERIF, Font.BOLD, 17);
    private static final Font CHOICE_FONT = new Font(Font.SANS_SERIF, Font.BOLD, 21);
    private static final Font DETAIL_FONT = new Font(Font.SANS_SERIF, Font.PLAIN, 15);

    private final GameCanvas canvas;
    private int selectedSize = 3;
    private Difficulty selectedDifficulty = Difficulty.MEDIUM;

    /** Creates a setup screen on the same canvas that displays the game. */
    NewGameMenu(GameCanvas canvas) {

        this.canvas = canvas;
    }

    /** Draws both groups of choices and the action that starts the selected puzzle. */
    void draw() {

        // Frame the upper part of the original artwork, above the in-game controls.
        canvas.picture(CENTER, 0.414, NumberDisplay.BACKGROUND_IMAGE, 1.21, 1.375);
        canvas.setPenColor(PANEL);
        canvas.filledRectangle(CENTER, 0.415, 0.375, 0.330);
        canvas.setPenColor(BRONZE);
        canvas.setPenRadius(0.002);
        canvas.rectangle(CENTER, 0.415, 0.375, 0.330);

        canvas.setFont(TITLE_FONT);
        canvas.setPenColor(IVORY);
        canvas.text(CENTER, 0.847, "Number Slide");
        drawSectionTitle(0.697, "Board size");
        drawSectionTitle(0.405, "Difficulty");

        for (int column = 0; column < 3; column++) {
            double x = columnCenter(column);
            drawSizeChoice(x, column + 3);
            drawDifficultyChoice(x, Difficulty.values()[column]);
        }

        canvas.setPenColor(GOLD);
        canvas.filledRectangle(CENTER, PLAY_Y, PLAY_HALF_WIDTH, PLAY_HALF_HEIGHT);
        canvas.setPenColor(PANEL.darker());
        canvas.setFont(CHOICE_FONT);
        canvas.text(CENTER, PLAY_Y, "Start puzzle");
        canvas.show();
    }

    /** Places a section label between two fine rules above its controls. */
    private void drawSectionTitle(double y, String label) {

        canvas.setPenColor(BRONZE);
        canvas.setPenRadius(0.002);
        canvas.line(0.115, y, CENTER - 0.078, y);
        canvas.line(CENTER + 0.078, y, 0.765, y);
        canvas.setFont(SECTION_FONT);
        canvas.setPenColor(IVORY);
        canvas.text(CENTER, y, label);
    }

    /** Shows the selected grid size as a miniature puzzle with its lower-right tile missing. */
    private void drawSizeChoice(double x, int size) {

        boolean selected = size == selectedSize;
        drawChoice(x, SIZE_Y, SIZE_HALF_HEIGHT, selected);
        double cell = 0.091 / size;
        canvas.setPenColor(selected ? GOLD : BRONZE);
        for (int row = 0; row < size; row++) {
            for (int col = 0; col < size; col++) {
                if (row == size - 1 && col == size - 1)
                    continue;
                double tileX = x + (col - (size - 1) / 2.0) * cell;
                double tileY = SIZE_Y + 0.020 + ((size - 1) / 2.0 - row) * cell;
                canvas.filledSquare(tileX, tileY, 0.42 * cell);
            }
        }
        canvas.setPenColor(IVORY);
        canvas.setFont(CHOICE_FONT);
        canvas.text(x, SIZE_Y - 0.053, size + " × " + size);
    }

    /** Shows the shortest-solution range alongside the difficulty name. */
    private void drawDifficultyChoice(double x, Difficulty difficulty) {

        drawChoice(x, DIFFICULTY_Y, DIFFICULTY_HALF_HEIGHT, difficulty == selectedDifficulty);
        canvas.setFont(CHOICE_FONT);
        canvas.setPenColor(IVORY);
        canvas.text(x, DIFFICULTY_Y + 0.014, difficulty.label());
        canvas.setFont(DETAIL_FONT);
        canvas.setPenColor(GOLD);
        canvas.text(x, DIFFICULTY_Y - 0.018, difficulty.moveRange());
    }

    /** Paints the face, border and selection mark of an option in either group. */
    private void drawChoice(double x, double y, double halfHeight, boolean selected) {

        canvas.setPenColor(selected ? SELECTED_CARD : CARD);
        canvas.filledRectangle(x, y, CHOICE_HALF_WIDTH, halfHeight);
        canvas.setPenColor(selected ? GOLD : BRONZE);
        canvas.setPenRadius(selected ? 0.004 : 0.002);
        canvas.rectangle(x, y, CHOICE_HALF_WIDTH, halfHeight);
        if (selected) {
            double tickX = x + CHOICE_HALF_WIDTH - 0.022;
            double tickY = y + halfHeight - 0.015;
            canvas.line(tickX - 0.005, tickY, tickX, tickY - 0.005);
            canvas.line(tickX, tickY - 0.005, tickX + 0.009, tickY + 0.006);
        }
    }

    /** Converts a choice index into the horizontal center used by drawing and hit testing. */
    private double columnCenter(int column) {

        return CENTER + (column - 1) * COLUMN_GAP;
    }

    /**
     * Changes a selection or starts a fresh puzzle using both current selections.
     *
     * @param x horizontal click location in canvas coordinates
     * @param y vertical click location in canvas coordinates
     * @return the chosen puzzle on Start, or null while the setup screen stays open
     */
    Board click(double x, double y) {

        if (Math.abs(x - CENTER) <= PLAY_HALF_WIDTH && Math.abs(y - PLAY_Y) <= PLAY_HALF_HEIGHT)
            return Board.createBoard(selectedSize, selectedDifficulty);

        for (int column = 0; column < 3; column++) {
            if (Math.abs(x - columnCenter(column)) > CHOICE_HALF_WIDTH)
                continue;
            if (Math.abs(y - SIZE_Y) <= SIZE_HALF_HEIGHT)
                selectedSize = column + 3;
            else if (Math.abs(y - DIFFICULTY_Y) <= DIFFICULTY_HALF_HEIGHT)
                selectedDifficulty = Difficulty.values()[column];
            else
                return null;
            draw();
            break;
        }
        return null;
    }
}
