package games.graphics;

import javax.imageio.ImageIO;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.HashMap;
import java.util.Map;

/** Implements the games' Princeton drawing coordinates on images with no window or screen device. */
public final class ImageCanvas implements GameCanvas, AutoCloseable {
    // Princeton draws at double resolution and measures pen widths against a 512-pixel canvas.
    private static final int RENDER_SCALE = 2;
    private static final int PEN_SCALE = 512;

    private final BufferedImage buffer;
    private final BufferedImage frame;
    private final Graphics2D pen;
    private final Graphics2D presenter;
    private final double pixelsPerX;
    private final double pixelsPerY;
    private final Map<String, BufferedImage> pictures = new HashMap<>();

    public ImageCanvas(int width, int height, double xMax, double yMax) {
        if (!(xMax > 0 && Double.isFinite(xMax) && yMax > 0 && Double.isFinite(yMax))) {
            throw new IllegalArgumentException("Canvas coordinate limits must be finite and positive");
        }
        pixelsPerX = width / xMax;
        pixelsPerY = height / yMax;
        buffer = new BufferedImage(RENDER_SCALE * width, RENDER_SCALE * height, BufferedImage.TYPE_INT_ARGB);
        frame = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        pen = buffer.createGraphics();
        pen.scale(RENDER_SCALE, RENDER_SCALE);
        pen.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        pen.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        pen.setBackground(Color.WHITE);
        setPenColor(Color.BLACK);
        setPenRadius(0.002);
        setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 16));
        presenter = frame.createGraphics();
        presenter.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        clear();
        show();
    }

    /** The last frame presented by show(), at the game's logical pixel dimensions. */
    public BufferedImage image() {
        return frame;
    }

    @Override
    public void clear() {
        pen.clearRect(0, 0, frame.getWidth(), frame.getHeight());
    }

    @Override
    public void show() {
        presenter.drawImage(buffer, 0, 0, frame.getWidth(), frame.getHeight(), null);
    }

    @Override
    public void setPenColor(Color color) {
        pen.setColor(color);
    }

    @Override
    public void setPenRadius(double radius) {
        pen.setStroke(new BasicStroke((float) (radius * PEN_SCALE), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
    }

    @Override
    public void setFont(Font font) {
        pen.setFont(font);
    }

    private double pixelY(double y) {
        return frame.getHeight() - y * pixelsPerY;
    }

    @Override
    public void line(double x0, double y0, double x1, double y1) {
        pen.draw(new Line2D.Double(x0 * pixelsPerX, pixelY(y0), x1 * pixelsPerX, pixelY(y1)));
    }

    private Rectangle2D bounds(double x, double y, double halfWidth, double halfHeight) {
        return new Rectangle2D.Double((x - halfWidth) * pixelsPerX, pixelY(y + halfHeight),
                2 * halfWidth * pixelsPerX, 2 * halfHeight * pixelsPerY);
    }

    @Override
    public void rectangle(double x, double y, double halfWidth, double halfHeight) {
        pen.draw(bounds(x, y, halfWidth, halfHeight));
    }

    @Override
    public void filledRectangle(double x, double y, double halfWidth, double halfHeight) {
        pen.fill(bounds(x, y, halfWidth, halfHeight));
    }

    @Override
    public void filledSquare(double x, double y, double halfLength) {
        pen.fill(bounds(x, y, halfLength, halfLength));
    }

    @Override
    public void filledCircle(double x, double y, double radius) {
        Ellipse2D circle = new Ellipse2D.Double();
        circle.setFrame(bounds(x, y, radius, radius));
        pen.fill(circle);
    }

    @Override
    public void text(double x, double y, String text) {
        FontMetrics metrics = pen.getFontMetrics();
        float left = (float) (x * pixelsPerX - metrics.stringWidth(text) / 2.0);
        float baseline = (float) (pixelY(y) + metrics.getDescent());
        pen.drawString(text, left, baseline);
    }

    @Override
    public void picture(double x, double y, String filename) {
        BufferedImage picture = pictures.computeIfAbsent(filename, ImageCanvas::readPicture);
        drawPicture(x, y, picture, picture.getWidth(), picture.getHeight());
    }

    @Override
    public void picture(double x, double y, String filename, double scaledWidth, double scaledHeight) {
        BufferedImage picture = pictures.computeIfAbsent(filename, ImageCanvas::readPicture);
        drawPicture(x, y, picture, scaledWidth * pixelsPerX, scaledHeight * pixelsPerY);
    }

    private void drawPicture(double x, double y, BufferedImage picture, double width, double height) {
        int left = (int) Math.round(x * pixelsPerX - width / 2);
        int top = (int) Math.round(pixelY(y) - height / 2);
        pen.drawImage(picture, left, top, (int) Math.round(width), (int) Math.round(height), null);
    }

    private static BufferedImage readPicture(String filename) {
        String path = filename.startsWith("/") ? filename : "/" + filename;
        try (InputStream input = ImageCanvas.class.getResourceAsStream(path)) {
            if (input == null) {
                throw new IllegalArgumentException("Missing game image: " + path);
            }
            BufferedImage picture = ImageIO.read(input);
            if (picture == null) {
                throw new IllegalArgumentException("Unrecognized game image: " + path);
            }
            return picture;
        } catch (IOException e) {
            throw new UncheckedIOException("Could not read game image: " + path, e);
        }
    }

    @Override
    public void close() {
        pen.dispose();
        presenter.dispose();
    }
}
