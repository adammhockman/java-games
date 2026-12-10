package games.tetris;

import edu.princeton.cs.algs4.Draw;
import games.graphics.GameCanvas;
import games.graphics.WindowedSession;

import java.awt.Color;
import java.awt.Font;

/** Paints a Tetris frame on the Princeton Draw window used by desktop players. */
record DrawCanvas(Draw draw) implements GameCanvas {
    static DrawCanvas open() {
        WindowedSession.requireInteractive();
        Draw draw = new Draw();
        draw.enableDoubleBuffering();
        draw.setCanvasSize(TetrisDisplay.CANVAS_WIDTH_PIXELS, TetrisDisplay.CANVAS_HEIGHT_PIXELS);
        draw.setTitle("Tetris");
        draw.setScale(0.0, 1.0);
        return new DrawCanvas(draw);
    }

    @Override public void clear() { draw.clear(); }
    @Override public void show() { draw.show(); }
    @Override public void setPenColor(Color color) { draw.setPenColor(color); }
    @Override public void setPenRadius(double radius) { draw.setPenRadius(radius); }
    @Override public void setFont(Font font) { draw.setFont(font); }
    @Override public void text(double x, double y, String text) { draw.text(x, y, text); }
    @Override public void line(double x0, double y0, double x1, double y1) { draw.line(x0, y0, x1, y1); }
    @Override public void square(double x, double y, double halfSize) { draw.square(x, y, halfSize); }
    @Override public void filledSquare(double x, double y, double halfSize) { draw.filledSquare(x, y, halfSize); }
    @Override public void filledCircle(double x, double y, double radius) { draw.filledCircle(x, y, radius); }
    @Override public void rectangle(double x, double y, double halfWidth, double halfHeight) {
        draw.rectangle(x, y, halfWidth, halfHeight);
    }
    @Override public void filledRectangle(double x, double y, double halfWidth, double halfHeight) {
        draw.filledRectangle(x, y, halfWidth, halfHeight);
    }
    @Override public void picture(double x, double y, String path) { draw.picture(x, y, path); }
    @Override public void picture(double x, double y, String path, double width, double height) {
        draw.picture(x, y, path, width, height);
    }
}
