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
import java.util.Map;
import java.util.Random;
import java.util.function.BooleanSupplier;

/** Handles one Tetris window. Input, gravity, and drawing all run on the event thread. */
public final class TetrisGame implements DrawListener {
    private static final int FALL_INTERVAL_MS = 500;
    private static final int MOVE_REPEAT_MS = 150;
    private static final int DROP_REPEAT_MS = 200;

    private final TetrisDisplay display;
    private final Runnable closeWindow;
    private final Timer gravity;
    private final Map<Integer, Control> controls;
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
        this.display = display;
        this.closeWindow = closeWindow;
        gravity = new Timer(FALL_INTERVAL_MS, event -> fall());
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
        if (gravity.isRunning()) return;
        if (display.clickNewGame(x, y)) {
            if (roundFinished) display.createNewGame();
            roundFinished = false;
            gravity.start();
            fall(); // As in the original game, the first step happens immediately.
        } else if (display.clickQuitGame(x, y)) {
            closeWindow.run();
        }
    }

    @Override public void keyPressed(int keyCode) {
        Control control = controls.get(keyCode);
        if (gravity.isRunning() && control != null) control.press();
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
        releaseKeys();
    }

    private void fall() {
        while (!display.down()) {
            if (!display.generatePiece()) {
                stopRound();
                roundFinished = true;
                System.out.println("Game Over - Score: " + display.getScore());
                display.displayNewGame();
                return;
            }
        }
        display.refresh();
    }
}
