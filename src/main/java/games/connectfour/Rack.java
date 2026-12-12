package games.connectfour;

import javax.swing.JPanel;
import javax.swing.KeyStroke;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.util.function.IntConsumer;

/** Paints the die-cut front plate over the moving counters in the rack's own coordinate system. */
final class Rack extends JPanel {
    private static final int WIDTH = 690, HEIGHT = 540;
    private static final int FIRST_X = 135, TOP_Y = 105, PITCH = 70, SLOT = 56;
    static final Color CORAL = new Color(0xFF7967), GOLD = new Color(0xFFD272);
    private static final Color IVORY = new Color(0xFFF3DB);
    private static final Path2D FACE = face();
    private static final Font SLOT_FONT = new Font("Monospaced", Font.BOLD, 14);

    private Position board = new Position();
    private int selected = 3;
    private int fallingCol = -1;
    private double progress;

    Rack(IntConsumer onDrop) {
        setOpaque(false);
        setFocusable(true);
        getAccessibleContext().setAccessibleName("Connect Four rack");
        getAccessibleContext().setAccessibleDescription("Use left and right to choose a column, then Enter to drop.");
        MouseAdapter mouse = new MouseAdapter() {
            @Override public void mouseMoved(MouseEvent event) {
                int col = columnAt(event);
                setCursor(Cursor.getPredefinedCursor(col >= 0 && acceptsInput() && board.hasRoom(col)
                        ? Cursor.HAND_CURSOR : Cursor.DEFAULT_CURSOR));
                if (col >= 0 && acceptsInput()) select(col);
            }
            @Override public void mousePressed(MouseEvent event) {
                if (event.getButton() != MouseEvent.BUTTON1) return;
                requestFocusInWindow();
                int col = columnAt(event);
                if (col >= 0 && acceptsInput()) {
                    select(col);
                    onDrop.accept(col);
                }
            }
        };
        addMouseListener(mouse);
        addMouseMotionListener(mouse);
        registerKeyboardAction(e -> select(Math.max(0, selected - 1)), KeyStroke.getKeyStroke(KeyEvent.VK_LEFT, 0), WHEN_FOCUSED);
        registerKeyboardAction(e -> select(Math.min(Position.COLUMNS - 1, selected + 1)), KeyStroke.getKeyStroke(KeyEvent.VK_RIGHT, 0), WHEN_FOCUSED);
        for (int key : new int[]{KeyEvent.VK_ENTER, KeyEvent.VK_SPACE}) {
            registerKeyboardAction(e -> onDrop.accept(selected), KeyStroke.getKeyStroke(key, 0), WHEN_FOCUSED);
        }
    }

    /** Updates the settled board and optional animation while preserving the selected column. */
    void showPosition(Position board, int fallingCol, double progress) {
        this.board = board;
        this.fallingCol = fallingCol;
        this.progress = progress;
        repaint();
    }

    private boolean acceptsInput() {
        return board.coralTurn() && !board.finished() && fallingCol < 0;
    }

    private void select(int col) {
        if (selected == col) return;
        selected = col;
        repaint();
    }

    private double scale() {
        return Math.min((double) getWidth() / WIDTH, (double) getHeight() / HEIGHT);
    }

    private int columnAt(MouseEvent event) {
        double scale = scale();
        if (scale <= 0) return -1;
        double x = (event.getX() - (getWidth() - WIDTH * scale) / 2) / scale;
        double y = (event.getY() - (getHeight() - HEIGHT * scale) / 2) / scale;
        if (y < 2 || y > 489) return -1;
        int col = (int) Math.floor((x - FIRST_X + PITCH / 2.0) / PITCH);
        return col >= 0 && col < Position.COLUMNS ? col : -1;
    }

    private static int x(int col) { return FIRST_X + PITCH * col; }
    private static int y(int row) { return TOP_Y + PITCH * (Position.ROWS - 1 - row); }

    private static Path2D face() {
        Path2D plate = new Path2D.Double(Path2D.WIND_EVEN_ODD);
        plate.append(new RoundRectangle2D.Double(86, 63, 518, 434, 24, 24), false);
        for (int col = 0; col < Position.COLUMNS; col++) {
            for (int row = 0; row < Position.ROWS; row++) {
                plate.append(new Ellipse2D.Double(x(col) - SLOT / 2, y(row) - SLOT / 2, SLOT, SLOT), false);
            }
        }
        return plate;
    }

    @Override protected void paintComponent(Graphics source) {
        Graphics2D g = (Graphics2D) source.create();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            int w = getWidth(), h = getHeight();
            if (w == 0 || h == 0) return;
            g.setPaint(new RadialGradientPaint(w * .5f, h * .48f, Math.max(w, h) * .63f,
                    new float[]{0, 1}, new Color[]{new Color(0x323957), new Color(0x161A2D)}));
            g.fillRoundRect(0, 0, w, h, 24, 24);
            double scale = scale();
            g.translate((w - WIDTH * scale) / 2, (h - HEIGHT * scale) / 2);
            g.scale(scale, scale);
            g.setColor(new Color(0x3A405A));
            for (int yy = 17; yy < HEIGHT; yy += 18)
                for (int xx = 12 + (yy % 36 == 17 ? 4 : 0); xx < WIDTH; xx += 18)
                    g.fillOval(xx, yy, 1, 1);

            g.setColor(new Color(0, 0, 0, 70));
            g.fillOval(49, 501, 591, 29);
            support(g, 61);
            support(g, 598);
            g.setColor(new Color(0x141626));
            g.fillRoundRect(86, 68, 518, 436, 24, 24);
            long wins = board.winningHoles();
            for (int col = 0; col < Position.COLUMNS; col++) {
                for (int row = 0; row < Position.ROWS; row++) {
                    int x = x(col), y = y(row);
                    long hole = Position.hole(col, row);
                    g.setPaint(new GradientPaint(x, y - 25, new Color(0x090F22), x, y + 26, new Color(0x29324B)));
                    g.fillOval(x - 30, y - 30, 60, 60);
                    if (((board.coral() | board.gold()) & hole) != 0)
                        counter(g, x, y + 1, 26, (board.coral() & hole) != 0, (wins & hole) != 0);
                }
            }
            if (fallingCol >= 0) {
                double bottom = y(board.height(fallingCol));
                double current = 22 + (bottom - 22) * progress * progress;
                counter(g, x(fallingCol), (int) Math.round(current), 26, board.coralTurn(), false);
            }
            g.setPaint(new GradientPaint(165, 49, new Color(0x7778D2), 429, 499, new Color(0x393F89)));
            g.fill(FACE);
            g.setStroke(new BasicStroke(1.8f));
            g.setColor(new Color(0xACABEF));
            g.drawRoundRect(87, 64, 516, 432, 23, 23);
            for (int col = 0; col < Position.COLUMNS; col++) {
                g.setFont(SLOT_FONT);
                g.setColor(acceptsInput() && selected == col ? IVORY : new Color(0xB5BAD3));
                g.drawString(Integer.toString(col + 1), x(col) - 4, 53);
                for (int row = 0; row < Position.ROWS; row++) {
                    g.setColor(new Color(0x353A72));
                    g.drawArc(x(col) - 28, y(row) - 28, SLOT, SLOT, 1, 178);
                    g.setColor(new Color(0xA5A2E8));
                    g.drawArc(x(col) - 28, y(row) - 28, SLOT, SLOT, 181, 178);
                }
            }
            for (int xx : new int[]{97, 592}) {
                for (int yy : new int[]{76, 484}) {
                    g.setColor(new Color(0xCED0E5));
                    g.fillOval(xx - 3, yy - 3, 6, 6);
                    g.setColor(new Color(0x434771));
                    g.drawLine(xx - 1, yy + 1, xx + 1, yy - 1);
                }
            }
            if (acceptsInput()) {
                int col = selected;
                if (board.hasRoom(col)) counter(g, x(col), 23, 12, true, false);
                else {
                    g.setColor(IVORY);
                    g.drawLine(x(col) - 6, 23, x(col) + 6, 23);
                }
            }
        } finally {
            g.dispose();
        }
    }

    /** Cast feet, end rails and rivets give the plate a freestanding cabinet silhouette. */
    private static void support(Graphics2D g, int x) {
        g.setPaint(new GradientPaint(x, 64, new Color(0xADB0EE), x + 30, 68, new Color(0x444982)));
        g.fillRoundRect(x, 78, 31, 427, 12, 12);
        g.setColor(new Color(0x8E91CE));
        g.fillRoundRect(x - 13, 491, 56, 18, 7, 7);
        g.setColor(new Color(0x333654));
        g.fillRoundRect(x - 13, 505, 56, 7, 5, 5);
        g.setColor(GOLD);
        g.fillRect(x + 8, 93, 4, 38);
        g.setColor(CORAL);
        g.fillRect(x + 15, 93, 3, 24);
    }

    /** A coral ring or a gold diamond also identifies the player without relying on hue. */
    private static void counter(Graphics2D g, int x, int y, int radius, boolean coral, boolean winner) {
        Color light = coral ? CORAL : GOLD;
        Color shadow = coral ? new Color(0xAC3F48) : new Color(0xBA792F);
        g.setPaint(new GradientPaint(x, y - radius, light.brighter(), x + radius / 3f, y + radius, shadow));
        g.fillOval(x - radius, y - radius, 2 * radius, 2 * radius);
        int ring = radius - 5;
        g.setStroke(new BasicStroke(winner ? 3f : 1.6f));
        g.setColor(winner ? IVORY : light);
        g.drawOval(x - ring, y - ring, ring * 2, ring * 2);
        g.setColor(shadow);
        int mark = radius / 3;
        if (coral) g.drawOval(x - mark, y - mark, mark * 2, mark * 2);
        else g.drawPolygon(new int[]{x, x + mark, x, x - mark}, new int[]{y - mark, y, y + mark, y}, 4);
        if (winner) {
            g.setColor(IVORY);
            g.fillOval(x - 3, y - 3, 6, 6);
        }
    }
}
