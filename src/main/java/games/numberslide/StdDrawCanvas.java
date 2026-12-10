package games.numberslide;

import edu.princeton.cs.algs4.StdDraw;
import games.graphics.GameCanvas;
import games.graphics.WindowedSession;

import java.awt.Color;
import java.awt.Font;

/** Number Slide's interactive drawing surface, backed by Princeton's shared window. */
final class StdDrawCanvas implements GameCanvas {
    private static final StdDrawCanvas INSTANCE = new StdDrawCanvas();

    private StdDrawCanvas() {}

    static GameCanvas interactive() {
        WindowedSession.requireInteractive();
        return INSTANCE;
    }

    @Override public void clear() { StdDraw.clear(); }
    @Override public void show() { StdDraw.show(); }
    @Override public void setPenColor(Color color) { StdDraw.setPenColor(color); }
    @Override public void setPenRadius(double radius) { StdDraw.setPenRadius(radius); }
    @Override public void setFont(Font font) { StdDraw.setFont(font); }

    @Override public void line(double x0, double y0, double x1, double y1) {
        StdDraw.line(x0, y0, x1, y1);
    }

    @Override public void rectangle(double x, double y, double halfWidth, double halfHeight) {
        StdDraw.rectangle(x, y, halfWidth, halfHeight);
    }

    @Override public void filledRectangle(double x, double y, double halfWidth, double halfHeight) {
        StdDraw.filledRectangle(x, y, halfWidth, halfHeight);
    }

    @Override public void square(double x, double y, double halfLength) {
        StdDraw.square(x, y, halfLength);
    }

    @Override public void filledSquare(double x, double y, double halfLength) {
        StdDraw.filledSquare(x, y, halfLength);
    }

    @Override public void filledCircle(double x, double y, double radius) {
        StdDraw.filledCircle(x, y, radius);
    }

    @Override public void text(double x, double y, String text) {
        StdDraw.text(x, y, text);
    }

    @Override public void picture(double x, double y, String filename) {
        StdDraw.picture(x, y, filename);
    }

    @Override public void picture(double x, double y, String filename, double scaledWidth, double scaledHeight) {
        StdDraw.picture(x, y, filename, scaledWidth, scaledHeight);
    }
}
