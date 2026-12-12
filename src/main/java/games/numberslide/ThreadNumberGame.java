package games.numberslide;

import edu.princeton.cs.algs4.StdDraw;

import java.awt.event.KeyEvent;
import java.util.concurrent.TimeUnit;

/**
 * Runs Number Slide's grid selection, player moves, and solution playback.
 * The game thread owns all drawing and polls input between playback frames.
 */
public class ThreadNumberGame {

    /** Display containing the current board and, while solving, its playback state. */
    private final NumberDisplay display;


/* **************************************************************************
 *            * Constructor and Accessor Methods *
 ***************************************************************************/

    /** Creates a game using the interactive Number Slide display. */
    public ThreadNumberGame() {

        this(new NumberDisplay());
    }

    /**
     * Creates a controller for the given display.
     *
     * @param display display that receives player and playback actions
     */
    ThreadNumberGame(NumberDisplay display) {

        this.display = display;
    }


/* **************************************************************************
 *            * User Interface Methods *
 ***************************************************************************/

    /** Runs successive games until interrupted, releasing any active search on exit. */
    public void run() {

        try {
            while (!Thread.currentThread().isInterrupted()) {
                display.startNewGame();
                if (Thread.currentThread().isInterrupted())
                    return;
                display.refresh();
                runUI();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } finally {
            display.cancelSolver();
        }
    }

    /**
     * Samples each mouse press once, including when the player holds Solve
     * down while the search finishes. A completed board remains on screen
     * until the player selects New Game.
     */
    private void runUI() throws InterruptedException {

        boolean mouseWasDown = true;
        boolean showingGoal = false;
        long frameDeadline = System.nanoTime();
        while (!Thread.currentThread().isInterrupted()) {
            long nowNanos = System.nanoTime();
            boolean mouseDown = StdDraw.isMousePressed();
            if (mouseDown && !mouseWasDown && handleClick(StdDraw.mouseX(), StdDraw.mouseY(), nowNanos))
                return;
            mouseWasDown = mouseDown;

            if (escapePressed())
                display.cancelSolver();
            display.advanceAnimation(nowNanos);

            if (!showingGoal && !display.isSliding() && !display.isSolving() && display.isGoal()) {
                display.refreshInverted();
                showingGoal = true;
            }
            frameDeadline = nextFrameDeadline(frameDeadline, System.nanoTime());
            TimeUnit.NANOSECONDS.sleep(frameDeadline - System.nanoTime());
        }
    }

    /**
     * Counts input and rendering time toward this frame's budget. If the frame
     * already overran, the next frame can start immediately with a new deadline.
     *
     * @param previousDeadline scheduled start of the current frame, in nanoseconds
     * @param afterRenderNanos current monotonic time after drawing
     * @return scheduled start of the next frame, in nanoseconds
     */
    static long nextFrameDeadline(long previousDeadline, long afterRenderNanos) {

        long next = previousDeadline + NumberDisplay.FRAME_INTERVAL_NANOS;
        return afterRenderNanos - next > 0 ? afterRenderNanos : next;
    }

    /**
     * Dispatches one click on the puzzle or either badge. The Solve badge
     * becomes Cancel throughout the search and solution playback.
     *
     * @param x horizontal click position in canvas coordinates
     * @param y vertical click position in canvas coordinates
     * @param nowNanos monotonic time of the click's frame
     * @return true when the player asks to return to the grid selection screen
     */
    boolean handleClick(double x, double y, long nowNanos) {

        if (display.clickNewGameBadge(x, y)) {
            display.cancelSolver();
            return true;
        }
        if (display.clickSolutionBadge(x, y)) {
            if (display.isSolving())
                display.cancelSolver();
            else if (!display.isGoal())
                display.runSolver();
        } else if (!display.isGoal()) {
            display.moveTileAt(x, y, nowNanos);
        }
        return false;
    }

    /**
     * Reads both the pressed state and queued keystrokes so a brief Escape
     * tap between two frames can still cancel playback.
     *
     * @return true when Escape is pressed or was typed since the last frame
     */
    private boolean escapePressed() {

        boolean escape = StdDraw.isKeyPressed(KeyEvent.VK_ESCAPE);
        while (StdDraw.hasNextKeyTyped()) {
            if (StdDraw.nextKeyTyped() == KeyEvent.VK_ESCAPE)
                escape = true;
        }
        return escape;
    }

}
