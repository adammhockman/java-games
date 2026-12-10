package games.numberslide;

import edu.princeton.cs.algs4.StdDraw;
import games.graphics.GameCanvas;

import java.awt.Color;
import java.awt.Font;
import java.util.concurrent.Future;
import java.util.concurrent.FutureTask;

/**
 * Class used to represent the game console / display.
 * Acts as a high-level controller of the underlying number puzzle board.
 * Also controls the animations when swapping the tiles.
 */
public class NumberDisplay {

    /** Current playable board, owned by the game loop. */
    private Board board;
    private final GameCanvas canvas;
    private final NewGameMenu newGameMenu;

    /** Active search and playback for the current board, or null during manual play. */
    private SolutionPlayback playback;

    /** Time to watch each settled position, in addition to the sliding animation. */
    private static final int SOLUTION_SWAP_TIME = 500;
    /** Duration of one tile slide in milliseconds. */
    private static final int ANIMATED_SWAP_TIME = 150;
    /** Time between animation frames at 40 frames per second. */
    static final int FRAME_TIME = 25;
    private static final Font BADGE_FONT = new Font(Font.SANS_SERIF, Font.BOLD, 13);
    private static final Color BADGE_RIM = new Color(209, 161, 79);
    private static final Color BADGE_FACE = new Color(69, 44, 17);
    private static final Color BADGE_TEXT = new Color(255, 230, 173);

    /** Full-frame artwork shared by the board and the setup screen. */
    static final String BACKGROUND_IMAGE = "graphics/numberslide_display_800px.png";

    /** Logical canvas dimensions and the corresponding drawing coordinates. */
    static final int CANVAS_WIDTH_PIXELS = 704;
    static final int CANVAS_HEIGHT_PIXELS = 800;
    static final double CANVAS_XSCALE = 22.0 / 25.0;
    static final double CANVAS_YSCALE = 1.0;

    /** Board offsets used to align tiles with the frame in the background image. */
    private static final double hBuffer = -0.0025;
    private static final double vBuffer = 0.005;
    public static final double boardXMin = 2.0 / 25.0 + hBuffer;
    public static final double boardXMax = 20.0 / 25.0 + hBuffer;
    public static final double boardYMin = 5.0 / 25.0 + vBuffer;
    public static final double boardYMax = 23.0 / 25.0 + vBuffer;

    /** Hit area of the Solve badge in canvas coordinates. */
    private static final double solverXMin = 2.0 / 25.0;
    private static final double solverXMax = 4.8 / 25.0;
    private static final double solverYMin = 1.4 / 25.0;
    private static final double solverYMax = 3.4 / 25.0;

    /** Hit area of the New Game badge in canvas coordinates. */
    private static final double newGameXMin = 16.8 / 25.0;
    private static final double newGameXMax = 20.0 / 25.0;
    private static final double newGameYMin = 1.0 / 25.0;
    private static final double newGameYMax = 3.5 / 25.0;


/* **************************************************************************
 *            * Constructor and Accessor Methods *
 ***************************************************************************/

    /**
     * Simple constructor. Assigns the active board to null.
     * Initializes the board later when the user chooses a board size.
     * Sets up the canvas and StdDraw with initial settings.
     */
    public NumberDisplay() {

        this(StdDrawCanvas.interactive());

        StdDraw.enableDoubleBuffering();
        StdDraw.setCanvasSize(CANVAS_WIDTH_PIXELS, CANVAS_HEIGHT_PIXELS);
        StdDraw.setXscale(0.0, CANVAS_XSCALE);
        StdDraw.setYscale(0.0, CANVAS_YSCALE);
        StdDraw.setTitle("Number Slide");

    }

    /**
     * Uses the supplied drawing surface for all board and menu frames.
     *
     * @param canvas interactive or offscreen drawing surface
     */
    NumberDisplay(GameCanvas canvas) {

        this.canvas = canvas;
        newGameMenu = new NewGameMenu(canvas);
    }

    /**
     * Accessor method used to obtain a reference to the Tile at the row and
     * column provided.
     *
     * @param row int row of Tile to return
     * @param col int column of Tile to return
     * @return Tile located at (row,col)
     */
    public Tile getTile(int row, int col) {

        return board.getTile(row, col);

    }


/* **************************************************************************
 *            * Draw Methods *
 ***************************************************************************/

    /**
     * Primary method used for updating the display.
     * Draws the board statically, with colors in their standard scheme.
     */
    public void refresh() {

        drawBackground();
        board.draw(canvas);
        canvas.show();

    }

    /**
     * Alternative method used for updating the display.
     * Draws the board statically, with colors in their inverted scheme.
     */
    public void refreshInverted() {

        drawBackground();
        board.invert();
        board.draw(canvas);
        canvas.show();
        board.invert();

    }

    /**
     * Animates a manual tile swap over the same interval as a solution move.
     */
    public void refreshAnimated() {

        int frames = ANIMATED_SWAP_TIME / FRAME_TIME;
        for (int i = 0; i <= frames; i++) {
            drawSlideFrame((double) i / frames);
            if (i < frames)
                sleep(FRAME_TIME);
        }
    }

    /**
     * Draws the last tile swap at a fraction of its total travel.
     *
     * @param progress zero at the source position and one at the destination
     */
    private void drawSlideFrame(double progress) {

        drawBackground();
        board.drawAnimated(canvas, progress);
        canvas.show();
    }

    /**
     * Repaints the entire play area on the back buffer. The opaque artwork
     * covers the previous frame, so the front buffer stays visible until show().
     */
    private void drawBackground() {

        double x = 0.5 * CANVAS_XSCALE;
        double y = 0.5 * CANVAS_YSCALE;

        canvas.picture(x, y, BACKGROUND_IMAGE);
        drawSolveBadge();

    }

    /**
     * Paints the center of the original medallion. Its label changes as soon
     * as a search starts, and stays Cancel until playback ends or is stopped.
     */
    private void drawSolveBadge() {

        double xCenter = (solverXMin + solverXMax) / 2;
        double yCenter = (solverYMin + solverYMax) / 2;

        canvas.setPenColor(BADGE_RIM);
        canvas.filledCircle(xCenter, yCenter, 0.033);
        canvas.setPenColor(BADGE_FACE);
        canvas.filledCircle(xCenter, yCenter, 0.0315);
        canvas.setFont(BADGE_FONT);
        canvas.setPenColor(BADGE_TEXT);
        canvas.text(xCenter, yCenter, isSolving() ? "Cancel" : "Solve");

    }


/* **************************************************************************
 *            * Game Dynamics Methods *
 ***************************************************************************/

    /**
     * Lets the player choose the grid size and difficulty before starting.
     * A held mouse button from the preceding screen must be released before
     * it can activate a menu control.
     */
    public void startNewGame() {

        cancelSolver();
        drawNewGameMenu();
        boolean mouseWasDown = StdDraw.isMousePressed();
        while (!Thread.currentThread().isInterrupted()) {
            boolean mouseDown = StdDraw.isMousePressed();
            if (mouseDown && !mouseWasDown && handleMenuClick(StdDraw.mouseX(), StdDraw.mouseY()))
                return;
            mouseWasDown = mouseDown;
            sleep(FRAME_TIME);
        }
    }

    /** Draws the setup screen with the player's current choices. */
    void drawNewGameMenu() {

        newGameMenu.draw();
    }

    /**
     * Dispatches one press to the setup screen and installs the board when Start is clicked.
     *
     * @param x horizontal click position in canvas coordinates
     * @param y vertical click position in canvas coordinates
     * @return true when the player starts a game
     */
    boolean handleMenuClick(double x, double y) {

        Board selected = newGameMenu.click(x, y);
        if (selected == null)
            return false;
        setBoard(selected);
        return true;
    }

    /**
     * Starts play on the supplied board and fits it to the board panel.
     *
     * @param board board to display
     */
    void setBoard(Board board) {

        cancelSolver();
        this.board = board;
        board.setScale(boardXMin, boardYMin, boardXMax, boardYMax);

    }

    /**
     * Attempts a player move at a canvas position during manual play.
     *
     * @param x horizontal click position
     * @param y vertical click position
     * @return true when the clicked tile moved into the blank
     */
    boolean moveTileAt(double x, double y) {

        return clickInsideBoard(x, y) && zeroSwapTile(clickRow(y), clickCol(x));
    }

    /**
     * Searches for a shortest route from the position currently on screen.
     * The worker receives a snapshot. The game loop owns the board, reads
     * player input, and applies the resulting slides during playback.
     */
    public void runSolver() {

        if (isSolving())
            return;

        playback = new SolutionPlayback(board);
        refresh();
    }

    /**
     * Tracks one search and its playback clock. Only the search task runs on
     * the worker. The remaining fields are used exclusively by the game loop.
     */
    private static class SolutionPlayback {

        private final FutureTask<int[]> search;
        private int[] moves;
        private int nextMove;
        private long phaseStart;
        private boolean sliding;

        /**
         * Captures the tile values before the background search begins.
         *
         * @param board current board on the game thread
         */
        private SolutionPlayback(Board board) {

            int[] tiles = board.tileValues();
            int size = board.dimension();
            search = new FutureTask<>(() -> Solver.shortestMoves(tiles, size));
            Thread.ofPlatform().daemon().name("number-slide-solver").start(search);
        }
    }

    /** @return true throughout the search, slide animations, and viewing pauses */
    boolean isSolving() {

        return playback != null;
    }

    /**
     * Stops the worker or replay and returns control at the last applied tile
     * position. Clearing the session also discards a result racing with cancellation.
     */
    void cancelSolver() {

        if (isSolving()) {
            playback.search.cancel(true);
            playback = null;
            refresh();
        }
    }

    /**
     * Draws the next frame when due, returning immediately between frames so
     * the game loop can process Cancel or New Game throughout a solution.
     * Every settled board, including the initial and final states, gets its
     * full viewing pause.
     *
     * @param nowMillis elapsed time from a monotonic clock, in milliseconds
     */
    void advanceSolver(long nowMillis) {

        if (!isSolving() || !playback.search.isDone())
            return;

        if (playback.moves == null) {
            if (playback.search.state() == Future.State.FAILED)
                throw new IllegalStateException("Number Slide search failed", playback.search.exceptionNow());
            playback.moves = playback.search.resultNow();
            if (playback.moves == null) {
                System.out.println("Board is unsolvable.");
                cancelSolver();
            } else {
                playback.phaseStart = nowMillis;
                refresh();
            }
            return;
        }

        long elapsed = nowMillis - playback.phaseStart;
        if (playback.sliding) {
            double progress = Math.min(1.0, (double) elapsed / ANIMATED_SWAP_TIME);
            drawSlideFrame(progress);
            if (progress == 1.0) {
                playback.sliding = false;
                playback.phaseStart = nowMillis;
            }
        } else if (elapsed >= SOLUTION_SWAP_TIME) {
            if (playback.nextMove == playback.moves.length) {
                cancelSolver();
                return;
            }
            int source = playback.moves[playback.nextMove++];
            int size = board.dimension();
            if (!board.zeroSwapTile(source / size, source % size))
                throw new IllegalStateException("Solution tile is not adjacent to the blank");
            playback.sliding = true;
            playback.phaseStart = nowMillis;
            drawSlideFrame(0.0);
        }
    }

    /**
     * Used to determine whether the board's current state is the target state.
     * Calls the board matching method.
     * Note: When isGoal() is true, the game is over.
     *
     * @return true if all tiles are in their correct location
     */
    public boolean isGoal() {

        return board.isGoal();

    }

    /**
     * Applies a manual tile swap while the player controls the board.
     *
     * @param row int row of tile to swap
     * @param col int column of tile to swap
     * @return true if swap was successful
     */
    public boolean zeroSwapTile(int row, int col) {

        return !isSolving() && board.zeroSwapTile(row, col);

    }

    /**
     * Organizes the Thread sleep() method in one location to reduce code re-use
     * when catching Exceptions / Interruptions
     *
     * @param millis long number of milliseconds to sleep
     */
    private void sleep(long millis) {

        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }

    }


/* **************************************************************************
 *            * Click Methods *
 ***************************************************************************/

    /**
     * Method used to check whether a user has clicked on the solution badge.
     *
     * @param x double x coordinate of click location
     * @param y double y coordinate of click location
     * @return true if (x,y) is inside the solution badge area
     */
    public boolean clickSolutionBadge(double x, double y) {

        boolean xBounded = solverXMin < x && x < solverXMax;
        boolean yBounded = solverYMin < y && y < solverYMax;

        return (xBounded && yBounded);
    }

    /**
     * Method used to check whether a user has clicked on the new game badge.
     *
     * @param x double x coordinate of click location
     * @param y double y coordinate of click location
     * @return true if (x,y) is inside the new game badge area
     */
    public boolean clickNewGameBadge(double x, double y) {

        boolean xBounded = newGameXMin < x && x < newGameXMax;
        boolean yBounded = newGameYMin < y && y < newGameYMax;

        return (xBounded && yBounded);

    }

    /**
     * Method used to check whether a user has clicked inside puzzle board.
     *
     * @param x double x coordinate of click location
     * @param y double y coordinate of click location
     * @return true if (x,y) is inside the total board area
     */
    public boolean clickInsideBoard(double x, double y) {

        boolean xBounded = boardXMin < x && x < boardXMax;
        boolean yBounded = boardYMin < y && y < boardYMax;

        return (xBounded && yBounded);

    }

    /**
     * Private helper method called when the user clicks inside the board.
     * Finds the nearest row in the board given the click location.
     *
     * @param y double click y-coordinate
     * @return int row closest or containing the y-coordinate
     */
    public int clickRow(double y) {

        double bracket = (boardYMax - boardYMin) / ((double) board.dimension());

        for (int row = 0; row < board.dimension(); row++) {
            double rowCutoff = boardYMax - (row + 1) * bracket;
            if (y > rowCutoff)
                return row;
        }

        return -1;

    }

    /**
     * Private helper method called when the user clicks inside the board.
     * Finds the nearest column in the board given the click location.
     *
     * @param x double click x-coordinate
     * @return int column closest or containing the x-coordinate
     */
    public int clickCol(double x) {

        double bracket = (boardXMax - boardXMin) / ((double) board.dimension());

        for (int col = 0; col < board.dimension(); col++) {
            double colCutoff = boardXMin + (col + 1) * bracket;
            if (x < colCutoff)
                return col;
        }

        return -1;

    }

/* **************************************************************************
 *            * Debug Methods *
 ***************************************************************************/

    /*
    public void drawSolutionArea() {

        canvas.setPenColor(Color.BLACK);
        canvas.setPenRadius(0.03);
        double xCenter = 0.5 * (solverXMin + solverXMax);
        double yCenter = 0.5 * (solverYMin + solverYMax);
        double halfWidth = 0.5 * (solverXMax - solverXMin);
        canvas.square(xCenter, yCenter, halfWidth);

    }
     */

    /*
    public void drawNewGameArea() {

        canvas.setPenColor(Color.BLACK);
        canvas.setPenRadius(0.03);
        double xCenter = 0.5 * (newGameXMin + newGameXMax);
        double yCenter = 0.5 * (newGameYMin + newGameYMax);
        double halfWidth = 0.5 * (newGameXMax - newGameXMin);
        canvas.square(xCenter, yCenter, halfWidth);

    }
     */

}
