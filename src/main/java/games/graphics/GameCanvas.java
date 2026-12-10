package games.graphics;

import java.awt.Color;
import java.awt.Font;

/** Drawing operations shared by the games, in their own bottom-left-origin coordinates. */
public interface GameCanvas {
    void clear();
    void show();

    void setPenColor(Color color);
    void setPenRadius(double radius);
    void setFont(Font font);

    void line(double x0, double y0, double x1, double y1);
    void rectangle(double x, double y, double halfWidth, double halfHeight);
    void filledRectangle(double x, double y, double halfWidth, double halfHeight);
    default void square(double x, double y, double halfLength) {
        rectangle(x, y, halfLength, halfLength);
    }
    void filledSquare(double x, double y, double halfLength);
    void filledCircle(double x, double y, double radius);
    void text(double x, double y, String text);
    void picture(double x, double y, String filename);
    void picture(double x, double y, String filename, double scaledWidth, double scaledHeight);
}
