package games.tetris;

import games.graphics.GameCanvas;

import java.awt.Color;
import java.awt.Font;
import java.util.Random;
import java.util.function.Supplier;

/**
 * A Display is conceptualized as a background display (an image), as well as
 * various components sitting on top that are dynamically generated / refreshed.
 * * (1) Background Image - contains the background picture as well as various
 * *     cosmetic in-lays and menu icons.
 * * (2) Board - the TetrisBoard itself. Can be called to draw after setting
 * *     certain display/canvas parameters.
 * * (3) Next Piece - The next TetrisPiece to be generated. Shown within a small
 * *     ambient grid and a text label above.
 * * (4) Score - Dynamic text label showing the total lines cleared so far.
 *
 * @author adamm.hockman@gmail.com
 */
public class TetrisDisplay {

    // ----- Static Constants
    // canvas size
    static final int CANVAS_WIDTH_PIXELS = 800;
    static final int CANVAS_HEIGHT_PIXELS = 800;

    // background display
    private static final String BACKGROUND_PICTURE = "graphics/tetris_display_800px.png";
    private static final String BACKGROUND_PICTURE_FADE = "graphics/tetris_display_fade_800px.png";
    private static final String NEW_GAME_MENU_PICTURE = "graphics/new_game_icon.png";
    private static final String QUIT_GAME_MENU_PICTURE = "graphics/quit_game_icon.png";

    // display constants
    private static final double NEW_GAME_OPACITY = 0.80;

    // mini-grid display
    static final int MINI_GRID_SIZE = 4;
    static final double MINI_GRID_SQUARE_SIZE = 1.0 / 24.0;
    private static final double MINI_GRID_RADIUS = 0.001;
    private static final Color MINI_GRID_COLOR = Color.LIGHT_GRAY;

    // next piece display
    private static final Font NEXT_PIECE_FONT = new Font("Courier", Font.BOLD, 24);
    private static final Color NEXT_PIECE_FONT_COLOR = Color.WHITE;

    // score display
    private static final Font SCORE_FONT = new Font("Courier", Font.BOLD, 24);
    private static final Color SCORE_COLOR = Color.WHITE;

    // auto play control, between the preview and score panels
    static final double AUTO_PLAY_X = 18.75 / 24.0;
    static final double AUTO_PLAY_Y = 11.25 / 24.0;
    private static final double AUTO_PLAY_HALF_WIDTH = 0.114;
    private static final double AUTO_PLAY_HALF_HEIGHT = 0.031;
    private static final Font AUTO_PLAY_FONT = new Font(Font.SANS_SERIF, Font.BOLD, 17);
    private static final Color AUTO_PLAY_FACE = new Color(25, 57, 54);
    private static final Color AUTO_PLAY_SELECTED = new Color(50, 79, 47);
    private static final Color AUTO_PLAY_RIM = new Color(192, 211, 155);

    // tetris board layout
    private static final double boardFrameXMin = 3.0 / 24.0;
    private static final double boardFrameXMax = 13.0 / 24.0;
    private static final double boardFrameYMin = 2.0 / 24.0;
    private static final double boardFrameYMax = 22.0 / 24.0;

    // next piece panel (6x8)
    private static final double pieceFrameBuffer = 0.25 / 24.0;
    private static final double pieceFrameXMin = 16.0 / 24.0 - pieceFrameBuffer;
    private static final double pieceFrameXMax = 22.0 / 24.0 - pieceFrameBuffer;
    private static final double pieceFrameYMin = 14.0 / 24.0 - pieceFrameBuffer;
    private static final double pieceFrameYMax = 22.0 / 24.0 - pieceFrameBuffer;

    // mini-grid (4x4) within next piece panel
    static final double miniGridXMin = pieceFrameXMin + (1.0 / 24.0);
    private static final double miniGridXMax = pieceFrameXMax - (1.0 / 24.0);
    private static final double miniGridYMin = pieceFrameYMin + (1.0 / 24.0);
    static final double miniGridYMax = pieceFrameYMax - (3.0 / 24.0);

    // score panel
    private static final double scoreFrameXMin = 18.0 / 24.0 - pieceFrameBuffer;
    private static final double scoreFrameXMax = 20.0 / 24.0 - pieceFrameBuffer;
    private static final double scoreFrameYMin = 7.0 / 24.0;
    private static final double scoreFrameYMax = 8.0 / 24.0;

    // menu icons
    private static final double newGameMenuX = 0.5;
    private static final double newGameMenuY = 0.5;
    private static final double newGameMenuSize = 1.0 / 2.0;

    private static final double quitGameMenuX = 1.0 / 10.0;
    private static final double quitGameMenuY = 1.0 / 10.0;
    private static final double quitGameMenuSize = 1.0 / 5.0;

    // ----- Display Specific Fields
    private final GameCanvas canvas;
    private final Random random;
    private TetrisBoard board;
    private final int boardHeight;
    private final int boardWidth;


/* ***************************************************************************
 *    * Constructors / Initialization and Get Methods
 ****************************************************************************/

    /**
     * Constructor uses the provided board height and width to create a new
     * game (and board), and initializes drawing parameters.
     *
     * @param boardHeight int board total rows
     * @param boardWidth int board total columns
     */
    public TetrisDisplay(int boardHeight, int boardWidth) {
        this(boardHeight, boardWidth, DrawCanvas::open, new Random());
    }

    TetrisDisplay(int boardHeight, int boardWidth, Supplier<GameCanvas> createCanvas, Random random) {
        this.random = random;
        this.boardHeight = boardHeight;
        this.boardWidth = boardWidth;

        // create a new game
        createNewGame();
        this.canvas = createCanvas.get();
    }

    /**
     * Private helper method used to create a new Tetris game.
     * We overwrite the Tetris board reference with a new board instance.
     * This method is called initially and then to play again after game over.
     */
    public void createNewGame() {

        // create a new TetrisBoard
        this.board = new TetrisBoard(boardHeight, boardWidth, random);

        // set board draw parameters
        board.setScale(boardFrameXMin, boardFrameYMin, boardFrameXMax, boardFrameYMax);

        // generate initial piece
        board.generatePiece();

    }

    /**
     * Used to create a new game. Creates a faded display of the background
     * and board. If starting from game over, the board will show the final
     * state and the score will be visible.
     */
    public synchronized void displayNewGame() {

        // clear display
        canvas.clear();

        // display faded background
        canvas.picture(0.5, 0.5, BACKGROUND_PICTURE_FADE);

        // draw everything with opacity set to global constant
        drawAdornments(NEW_GAME_OPACITY);
        board.draw(canvas, NEW_GAME_OPACITY);
        drawPieceFrame(NEW_GAME_OPACITY);
        drawScoreFrame(NEW_GAME_OPACITY);

        // show new game menu icon
        canvas.picture(newGameMenuX, newGameMenuY, NEW_GAME_MENU_PICTURE, newGameMenuSize, newGameMenuSize);

        // show quit game menu icon
        canvas.picture(quitGameMenuX, quitGameMenuY, QUIT_GAME_MENU_PICTURE, quitGameMenuSize, quitGameMenuSize);

        drawAutoPlayButton(false);

        // display canvas
        canvas.show();

    }

    /**
     * Accessor method used to extract the current score.
     * @return int total lines cleared
     */
    public int getScore() {

        return board.score();

    }


/* ***************************************************************************
 *    * Draw / Display Methods
 ****************************************************************************/

    /**
     * Primary method used to display the canvas, the various frames and components,
     * and any changes as they happen. Method is called after game has already begun.
     */
    public void refresh() {
        refresh(false);
    }

    /** Draws a frame with the control for the current play mode. */
    synchronized void refresh(boolean autoPlaying) {

        // clear display
        canvas.clear();

        // display background
        canvas.picture(0.5, 0.5, BACKGROUND_PICTURE);

        // draw miscellaneous embellishments
        drawAdornments(1.0);

        // draw the board frame
        board.draw(canvas, 1.0);

        // draw next piece frame
        drawPieceFrame(1.0);

        // draw current score
        drawScoreFrame(1.0);

        drawAutoPlayButton(autoPlaying);

        // display canvas
        canvas.show();

    }

    /** Draws the Start or Stop control at the same position throughout the round. */
    private void drawAutoPlayButton(boolean autoPlaying) {
        canvas.setPenColor(new Color(16, 32, 26, 130));
        canvas.filledRectangle(AUTO_PLAY_X, AUTO_PLAY_Y - 0.004, AUTO_PLAY_HALF_WIDTH, AUTO_PLAY_HALF_HEIGHT);
        canvas.setPenColor(autoPlaying ? AUTO_PLAY_SELECTED : AUTO_PLAY_FACE);
        canvas.filledRectangle(AUTO_PLAY_X, AUTO_PLAY_Y, AUTO_PLAY_HALF_WIDTH, AUTO_PLAY_HALF_HEIGHT);
        canvas.setPenColor(AUTO_PLAY_RIM);
        canvas.setPenRadius(0.003);
        canvas.rectangle(AUTO_PLAY_X, AUTO_PLAY_Y, AUTO_PLAY_HALF_WIDTH, AUTO_PLAY_HALF_HEIGHT);
        double iconX = AUTO_PLAY_X - AUTO_PLAY_HALF_WIDTH + 0.021;
        if (autoPlaying) {
            canvas.filledSquare(iconX, AUTO_PLAY_Y, 0.007);
        } else {
            canvas.line(iconX - 0.006, AUTO_PLAY_Y - 0.008, iconX + 0.008, AUTO_PLAY_Y);
            canvas.line(iconX + 0.008, AUTO_PLAY_Y, iconX - 0.006, AUTO_PLAY_Y + 0.008);
            canvas.line(iconX - 0.006, AUTO_PLAY_Y + 0.008, iconX - 0.006, AUTO_PLAY_Y - 0.008);
        }
        canvas.setFont(AUTO_PLAY_FONT);
        canvas.setPenColor(Color.WHITE);
        canvas.text(AUTO_PLAY_X + 0.012, AUTO_PLAY_Y, autoPlaying ? "Stop Auto Play" : "Start Auto Play");
    }

    /**
     * Private method used to label and display the Tetris piece in queue.
     * @param opacity display parameter between 0.0 and 1.0
     */
    private synchronized void drawPieceFrame(double opacity) {

        // calculate display parameters
        String frameText = "Next Piece";
        int alpha = (int)(opacity * 255);
        Color fade = new Color(NEXT_PIECE_FONT_COLOR.getRed(), NEXT_PIECE_FONT_COLOR.getGreen(), NEXT_PIECE_FONT_COLOR.getBlue(), alpha);

        // calculate label center coordinates
        double frameTextX = 0.5 * (pieceFrameXMin + pieceFrameXMax);
        double frameTextY = pieceFrameYMin + (7.0 / 8.0) * (pieceFrameYMax - pieceFrameYMin);

        // draw label
        canvas.setFont(NEXT_PIECE_FONT);
        canvas.setPenColor(fade);
        canvas.text(frameTextX, frameTextY, frameText);

        // draw mini-grid
        drawMiniGrid(opacity);

        // draw active piece within a 4x4 grid
        drawNextPiece(opacity);

    }

    /**
     * Used to draw the ambient miniature grid holding the next piece.
     * @param opacity display parameter between 0.0 and 1.0
     */
    private synchronized void drawMiniGrid(double opacity) {

        // calculate draw parameters
        int alpha = (int)(opacity * 255);
        Color lg = MINI_GRID_COLOR;
        Color fade = new Color(lg.getRed(), lg.getGreen(), lg.getBlue(), alpha);

        // update the canvas
        canvas.setPenColor(fade);
        canvas.setPenRadius(MINI_GRID_RADIUS);

        // draw horizontal lines
        for (int row = 0; row <= MINI_GRID_SIZE; row++) {
            double y = miniGridYMin + row * MINI_GRID_SQUARE_SIZE;
            canvas.line(miniGridXMin, y, miniGridXMax, y);
        }

        // draw vertical lines
        for (int col = 0; col <= MINI_GRID_SIZE; col++) {
            double x = miniGridXMin + col * MINI_GRID_SQUARE_SIZE;
            canvas.line(x, miniGridYMin, x, miniGridYMax);
        }

    }

    /**
     * Used to draw the next piece in queue to be generated.
     * Shown in a mini-grid separate from the main board display.
     * @param opacity display parameter between 0.0 and 1.0
     */
    private void drawNextPiece(double opacity) {

        // access the next piece from board
        TetrisPiece nextPiece = board.getNextPiece();
        if (nextPiece == null)
            return;

        // Center the queued piece on whole grid cells, preserving its spawn orientation.
        int[] cells = nextPiece.getCoordinates();
        int width = nextPiece.getBoardWidth();
        int top = cells[0] / width, bottom = top;
        int left = cells[0] % width, right = left;
        for (int cell : cells) {
            top = Math.min(top, cell / width);
            bottom = Math.max(bottom, cell / width);
            left = Math.min(left, cell % width);
            right = Math.max(right, cell % width);
        }
        int firstRow = (MINI_GRID_SIZE - (bottom - top + 1)) / 2;
        int firstCol = (MINI_GRID_SIZE - (right - left + 1)) / 2;
        for (int cell : cells) {
            int row = firstRow + cell / width - top;
            int col = firstCol + cell % width - left;
            drawNextPieceSquare(row, col, opacity);
        }

    }

    /**
     * Private helper method used to display an individual square of the
     * next piece coordinates.
     * @param row int square row location
     * @param col int square column location
     * @param opacity display parameter between 0.0 and 1.0
     */
    private synchronized void drawNextPieceSquare(int row, int col, double opacity) {

        // calculate display parameters
        double squareHalfLength = 0.5 * MINI_GRID_SQUARE_SIZE;
        double x = miniGridXMin + squareHalfLength + col * MINI_GRID_SQUARE_SIZE;
        double y = miniGridYMax - squareHalfLength - row * MINI_GRID_SQUARE_SIZE;
        int alpha = (int)(opacity * 255);

        // calculate color and draw color interior
        Color sqColor = board.getNextPiece().getPieceColor();
        sqColor = new Color(sqColor.getRed(), sqColor.getGreen(), sqColor.getBlue(), alpha);
        canvas.setPenColor(sqColor);
        canvas.filledSquare(x, y, squareHalfLength);

        // lightly outline each square in black
        Color fadeBlack = new Color(0, 0, 0, (int)(opacity * 255));
        canvas.setPenColor(fadeBlack);
        canvas.setPenRadius(0.0005);
        canvas.square(x, y, squareHalfLength);

    }

    /**
     * Used to draw the current score.
     * @param opacity display parameter between 0.0 and 1.0
     */
    private synchronized void drawScoreFrame(double opacity) {

        // calculate display parameters
        int alpha = (int)(opacity * 255);
        Color sc = SCORE_COLOR;
        Color fade = new Color(sc.getRed(), sc.getGreen(), sc.getBlue(), alpha);
        double scoreX = 0.5 * (scoreFrameXMin + scoreFrameXMax);
        double scoreY = 0.5 * (scoreFrameYMin + scoreFrameYMax);

        // get score value
        int score = board.score();
        String textScore = Integer.toString(score);

        // update and display
        canvas.setFont(SCORE_FONT);
        canvas.setPenColor(fade);
        canvas.text(scoreX, scoreY, textScore);

    }

    /**
     * Used to draw any embellishments or adornments to the display.
     * Currently displays a layered border around the entire canvas.
     * Can be customized.
     * @param opacity display parameter between 0.0 and 1.0
     */
    private synchronized void drawAdornments(double opacity) {

        // update display parameters
        int alpha = (int)(opacity * 255);

        Color fadeBlack = new Color(0, 0, 0, alpha);
        Color fadeGreen = new Color(74, 103, 65, alpha);

        double blackWidth = 0.001;
        double greenWidth = 0.005;

        double gapDist = 0.005;

        // draw black solid border around entire canvas
        canvas.setPenColor(fadeBlack);
        canvas.setPenRadius(blackWidth);
        canvas.square(0.5, 0.5, 0.5);
        canvas.square(0.5, 0.5, 0.5 - gapDist);

        // draw forest green solid inside border around entire canvas
        canvas.setPenColor(fadeGreen);
        canvas.setPenRadius(greenWidth);
        canvas.square(0.5, 0.5, 0.5 - 0.5 * gapDist);

    }


/* ***************************************************************************
 *    * Accessor Methods to Move Active Piece
 * ***************************************************************************/

    /** Copies the board and visible preview for the auto player's background search. */
    TetrisAutoPlayer.Snapshot snapshotForAutoPlay() {
        return board.snapshotForAutoPlay();
    }

    /**
     * Public accessor method to access Board controls.
     * Attempts to generate a new piece.
     * @return boolean true to indicate new piece was generated
     */
    public boolean generatePiece() {

        return board.generatePiece();

    }

    /**
     * Public accessor method to access Board controls.
     * Attempts to move the active piece left.
     * @return boolean true to indicate piece was moved
     */
    public boolean left() {

        return board.left();

    }

    /**
     * Public accessor method to access Board controls.
     * Attempts to move the active piece right.
     * @return boolean true to indicate piece was moved
     */
    public boolean right() {

        return board.right();
    }

    /**
     * Public accessor method to access Board controls.
     * Attempts to move the active piece down.
     * @return boolean true to indicate piece was moved
     */
    public boolean down() {

        return board.down();

    }

    /**
     * Public accessor method to access Board controls.
     * Attempts to rotate the active piece.
     * @return boolean true to indicate piece was rotated
     */
    public boolean rotate() {

        return board.rotate();

    }

    /**
     * Public accessor method to access Board controls.
     * Attempts to drop the active piece by repeatedly dropping it..
     */
    public void dropPiece() {

        while (true) {
            if (!board.down())
                return;
        }

    }

/* ***************************************************************************
 *    * Menu Click Methods
 * ***************************************************************************/

    /** Returns whether the click falls within the painted auto play control. */
    boolean clickAutoPlay(double x, double y) {
        return Math.abs(x - AUTO_PLAY_X) <= AUTO_PLAY_HALF_WIDTH
                && Math.abs(y - AUTO_PLAY_Y) <= AUTO_PLAY_HALF_HEIGHT;
    }

    /**
     * Allows for threads to check for click locations when performing
     * UI actions.
     * Takes two coordinates (x,y) both between 0 and 1, and checks if
     * the location is in the new game menu icon window.
     *
     * @return true if (x,y) is in the new game icon window
     */
    public boolean clickNewGame(double x, double y) {

        double halfWindow = 0.5 * newGameMenuSize;

        boolean xWindow = newGameMenuX - halfWindow < x && x < newGameMenuX + halfWindow;
        boolean yWindow = newGameMenuY - halfWindow < y && y < newGameMenuY + halfWindow;

        return (xWindow && yWindow);

    }

    /**
     * Allows for threads to check for click locations when performing
     * UI actions.
     * Takes two coordinates (x,y) both between 0 and 1, and checks if
     * the location is in the quit game menu icon window.
     *
     * @return true if (x,y) is in the quit game icon window
     */
    public boolean clickQuitGame(double x, double y) {

        double halfWindow = 0.5 * quitGameMenuSize;

        boolean xWindow = quitGameMenuX - halfWindow < x && x < quitGameMenuX + halfWindow;
        boolean yWindow = quitGameMenuY - halfWindow < y && y < quitGameMenuY + halfWindow;

        return (xWindow && yWindow);

    }


/* ***************************************************************************
 *    * Test Client
 * ***************************************************************************/

    // DEBUG: Test client for debugging
    /*
    public static void main(String[] args) {

        int testH = 24;
        int testW = 12;

        TetrisDisplay td = new TetrisDisplay(testH, testW);
        td.refresh();

    }
     */

}
