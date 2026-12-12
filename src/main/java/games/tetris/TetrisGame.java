package games.tetris;

import edu.princeton.cs.algs4.Draw;
import edu.princeton.cs.algs4.DrawListener;
import games.graphics.WindowedSession;

import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.WindowConstants;
import java.awt.EventQueue;
import java.awt.Window;
import java.awt.event.KeyEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.Executor;
import java.util.concurrent.FutureTask;
import java.util.function.BooleanSupplier;

/** Handles one Tetris window. Input, gravity, and drawing all run on the event thread. */
public final class TetrisGame implements DrawListener {
    private static final int FALL_INTERVAL_MS = 500;
    private static final int MOVE_REPEAT_MS = 150;
    private static final int DROP_REPEAT_MS = 200;
    private static final int AUTO_STEP_MS = 75;

    private final TetrisDisplay display;
    private final Runnable closeWindow;
    private final Timer gravity;
    private final Timer autoPlay;
    private final Executor searchExecutor;
    private final Map<Integer, Control> controls;
    private FutureTask<List<TetrisAutoPlayer.Move>> search;
    private Iterator<TetrisAutoPlayer.Move> route;
    private boolean roundFinished;

    public static void start() {
        WindowedSession.requireInteractive();
        EventQueue.invokeLater(() -> {
            DrawCanvas canvas = DrawCanvas.open();
            TetrisDisplay display = new TetrisDisplay(20, 10, () -> canvas, new Random());
            TetrisGame game = new TetrisGame(display, canvas.draw()::close);
            game.attachWindow(canvas.draw());
        });
    }

    TetrisGame(TetrisDisplay display, Runnable closeWindow) {
        this(display, closeWindow, Thread::startVirtualThread);
    }

    /** The preview supplies a synchronous executor to step the same timers deterministically. */
    TetrisGame(TetrisDisplay display, Runnable closeWindow, Executor searchExecutor) {
        this.display = display;
        this.closeWindow = closeWindow;
        this.searchExecutor = searchExecutor;
        gravity = new Timer(FALL_INTERVAL_MS, event -> fall());
        autoPlay = new Timer(AUTO_STEP_MS, event -> advanceAutoPlay());
        controls = Map.of(
                KeyEvent.VK_LEFT,  move(display::left),
                KeyEvent.VK_RIGHT, move(display::right),
                KeyEvent.VK_DOWN,  move(display::down),
                KeyEvent.VK_SPACE, move(display::rotate),
                KeyEvent.VK_UP,    new Control(DROP_REPEAT_MS, () -> {
                    display.dropPiece();
                    display.refresh();
                })
        );

        display.displayNewGame();
    }

    private void attachWindow(Draw draw) {
        Window window = SwingUtilities.getWindowAncestor(draw.getJLabel());
        WindowAdapter lifecycle = new WindowAdapter() {
            @Override public void windowLostFocus(WindowEvent event) {
                releaseKeys();
            }

            @Override public void windowClosing(WindowEvent event) {
                stopRound();
            }

            @Override public void windowClosed(WindowEvent event) {
                stopRound();
            }
        };
        window.addWindowFocusListener(lifecycle);
        window.addWindowListener(lifecycle);
        draw.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        draw.addListener(this);
    }

    @Override public void mousePressed(double x, double y) {
        if (display.clickAutoPlay(x, y)) {
            if (!gravity.isRunning()) startRound();
            if (gravity.isRunning()) toggleAutoPlay();
        } else if (!gravity.isRunning()) {
            if (display.clickNewGame(x, y)) startRound();
            else if (display.clickQuitGame(x, y)) closeWindow.run();
        }
    }

    private void startRound() {
        if (roundFinished) display.createNewGame();
        roundFinished = false;
        gravity.start();
        fall(); // As in the original game, the first step happens immediately.
    }

    @Override public void keyPressed(int keyCode) {
        Control control = controls.get(keyCode);
        if (gravity.isRunning() && !autoPlay.isRunning() && control != null) control.press();
    }

    @Override public void keyReleased(int keyCode) {
        Control control = controls.get(keyCode);
        if (control != null) control.repeat().stop();
    }

    private Control move(BooleanSupplier tryMove) {
        return new Control(MOVE_REPEAT_MS, () -> {
            if (tryMove.getAsBoolean()) display.refresh();
        });
    }

    private record Control(Runnable action, Timer repeat) {
        Control(int delay, Runnable action) {
            this(action, new Timer(delay, event -> action.run()));
        }

        void press() {
            if (repeat.isRunning()) return; // Ignore duplicate presses from OS key repeat.
            repeat.start();
            action.run();
        }
    }

    private void releaseKeys() {
        controls.values().forEach(control -> control.repeat().stop());
    }

    void stopRound() {
        gravity.stop();
        autoPlay.stop();
        clearRoute();
        releaseKeys();
    }

    /** Advances real gravity even while the auto player is thinking or steering. */
    void fall() {
        if (!gravity.isRunning()) return;
        boolean spawned = false;
        while (!display.down()) {
            if (!display.generatePiece()) {
                stopRound();
                roundFinished = true;
                System.out.println("Game Over - Score: " + display.getScore());
                display.displayNewGame();
                return;
            }
            spawned = true;
        }
        if (autoPlay.isRunning() && (spawned || route == null || route.hasNext())) planRoute();
        display.refresh(autoPlay.isRunning());
    }

    /** Switches control of the current piece without restarting its gravity timer. */
    private void toggleAutoPlay() {
        releaseKeys();
        if (autoPlay.isRunning()) {
            autoPlay.stop();
            clearRoute();
        } else {
            autoPlay.start();
            planRoute();
        }
        display.refresh(autoPlay.isRunning());
    }

    /** Starts a search from the current pose. Only the event thread reads or moves live pieces. */
    private void planRoute() {
        clearRoute();
        TetrisAutoPlayer.Snapshot position = display.snapshotForAutoPlay();
        search = new FutureTask<>(() -> TetrisAutoPlayer.plan(position));
        searchExecutor.execute(search);
    }

    private void clearRoute() {
        if (search != null) {
            search.cancel(true);
            search = null;
        }
        route = null;
    }

    /** Performs at most one legal action per timer tick so every move gets its own frame. */
    void advanceAutoPlay() {
        if (!autoPlay.isRunning()) return;
        if (search != null) {
            if (!search.isDone()) return;
            route = search.resultNow().iterator();
            search = null;
        }
        if (!route.hasNext()) return; // A hard-dropped piece waits for the usual gravity lock.
        boolean moved = switch (route.next()) {
            case LEFT -> display.left();
            case RIGHT -> display.right();
            case DOWN -> display.down();
            case ROTATE -> display.rotate();
            case DROP -> {
                display.dropPiece();
                yield true;
            }
        };
        if (moved) display.refresh(true);
        else planRoute();
    }
}
