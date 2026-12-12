package games.boggle;

import javax.swing.JPanel;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.AffineTransform;
import java.awt.geom.Path2D;
import java.util.ArrayList;
import java.util.List;

/** Walnut dice tray, including pointer hit testing in the same coordinates as its painted faces. */
final class DiceTray extends JPanel {
    private static final int SIDE = 480;
    private static final int FIRST = 84;
    private static final int STEP = 104;
    private static final Color WOOD = new Color(0xAA6840);
    private static final Color BRASS = new Color(0xD4AE6E);
    private static final Color TEAL = new Color(0x195552);
    private static final Color IVORY = new Color(0xF5E9CF);
    private static final Font LETTER = new Font("Georgia", Font.BOLD, 55);

    interface Input {
        void traceChanged(String word);
        void submitTrace();
    }

    private final List<Integer> path = new ArrayList<>();
    private BoggleBoard board;
    private boolean active;
    private boolean dragged;
    private int pressedCell = -1;
    private int hovered = -1;

    DiceTray(Input input) {
        setOpaque(false);
        setPreferredSize(new Dimension(478, 478));
        setMinimumSize(new Dimension(200, 200));
        getAccessibleContext().setAccessibleName("Boggle dice tray");
        MouseAdapter pointer = new MouseAdapter() {
            @Override public void mousePressed(MouseEvent event) {
                if (!active || event.getButton() != MouseEvent.BUTTON1) return;
                pressedCell = cellAt(event.getPoint());
                dragged = false;
                if (pressedCell < 0) return;
                if (!path.isEmpty() && path.getLast() == pressedCell) {
                    pressedCell = -1;
                    input.submitTrace();
                } else if (extend(pressedCell)) {
                    input.traceChanged(word());
                }
            }

            @Override public void mouseDragged(MouseEvent event) {
                if (!active || pressedCell < 0) return;
                int cell = cellAt(event.getPoint());
                if (cell >= 0 && extend(cell)) {
                    dragged = true;
                    input.traceChanged(word());
                }
            }

            @Override public void mouseReleased(MouseEvent event) {
                if (active && dragged && event.getButton() == MouseEvent.BUTTON1) input.submitTrace();
                dragged = false;
                pressedCell = -1;
            }

            @Override public void mouseMoved(MouseEvent event) { hover(cellAt(event.getPoint())); }
            @Override public void mouseExited(MouseEvent event) { hover(-1); }
        };
        addMouseListener(pointer);
        addMouseMotionListener(pointer);
    }

    void showBoard(BoggleBoard board, boolean active) {
        this.board = board;
        this.active = active;
        hovered = -1;
        pressedCell = -1;
        dragged = false;
        clearPath();
        setCursor(Cursor.getPredefinedCursor(active ? Cursor.HAND_CURSOR : Cursor.DEFAULT_CURSOR));
        if (board != null) {
            StringBuilder faces = new StringBuilder("Dice, row by row:");
            for (int cell = 0; cell < BoggleBoard.COUNT; cell++) faces.append(" ").append(board.letters(cell));
            getAccessibleContext().setAccessibleDescription(faces.toString());
        }
    }

    void clearPath() {
        path.clear();
        repaint();
    }

    void showPath(int[] cells) {
        path.clear();
        for (int cell : cells) path.add(cell);
        repaint();
    }

    private void hover(int cell) {
        if (active && hovered != cell) {
            hovered = cell;
            repaint();
        }
    }

    /** Dragging back onto the preceding die erases the last step. */
    private boolean extend(int cell) {
        if (path.size() >= 2 && path.get(path.size() - 2) == cell) {
            path.removeLast();
        } else if (path.isEmpty() || (BoggleBoard.neighbors(path.getLast(), cell) && !path.contains(cell))) {
            path.add(cell);
        } else {
            return false;
        }
        repaint();
        return true;
    }

    private String word() {
        StringBuilder word = new StringBuilder();
        for (int cell : path) word.append(board.letters(cell));
        return word.toString();
    }

    private static int x(int cell) { return FIRST + STEP * (cell % BoggleBoard.SIZE); }
    private static int y(int cell) { return FIRST + STEP * (cell / BoggleBoard.SIZE); }

    private double scale() { return Math.max(1, Math.min(getWidth(), getHeight())) / (double) SIDE; }

    Point centerOf(int cell) {
        double scale = scale();
        return new Point((int) Math.round((getWidth() - SIDE * scale) / 2 + x(cell) * scale),
                (int) Math.round((getHeight() - SIDE * scale) / 2 + y(cell) * scale));
    }

    private int cellAt(Point point) {
        for (int cell = 0; cell < BoggleBoard.COUNT; cell++) {
            Point center = centerOf(cell);
            if (Math.abs(point.x - center.x) <= 45 * scale()
                    && Math.abs(point.y - center.y) <= 45 * scale()) return cell;
        }
        return -1;
    }

    @Override protected void paintComponent(Graphics source) {
        super.paintComponent(source);
        Graphics2D g = (Graphics2D) source.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        double scale = scale();
        g.translate((getWidth() - SIDE * scale) / 2, (getHeight() - SIDE * scale) / 2);
        g.scale(scale, scale);
        paintFrame(g);
        if (board == null) {
            paintLid(g);
        } else {
            for (int cell = 0; cell < BoggleBoard.COUNT; cell++) {
                boolean selected = path.contains(cell);
                double angle = ((cell * 7 + board.face(cell)) % 7 - 3) * .6;
                paintDie(g, x(cell), y(cell), angle, board.letters(cell), selected, hovered == cell && active);
            }
            paintThread(g);
        }
        g.dispose();
    }

    private static void paintFrame(Graphics2D g) {
        g.setColor(new Color(0x101C1A));
        g.fillRoundRect(3, 7, 474, 470, 26, 26);
        g.setPaint(new GradientPaint(0, 0, new Color(0xC79866), 420, 480, new Color(0x6B402D)));
        g.fillRoundRect(4, 3, 472, 468, 26, 26);
        g.setStroke(new BasicStroke(2));
        for (int inset : new int[]{7, 10, 17, 21}) {
            g.setColor(inset % 2 == 0 ? WOOD : new Color(0xD5AB79));
            g.drawRoundRect(inset, inset - 1, SIDE - 2 * inset, SIDE - 2 * inset - 8, 24, 24);
        }
        g.setPaint(new GradientPaint(20, 20, new Color(0x0C3234), 450, 450, new Color(0x245B52)));
        g.fillRoundRect(26, 25, 428, 425, 19, 19);
        g.setColor(new Color(193, 184, 131, 32));
        for (int yy = 33; yy < 444; yy += 7)
            for (int xx = 32 + yy % 5; xx < 450; xx += 9) g.drawLine(xx, yy, xx + 1, yy + 1);
        for (int xx : new int[]{17, 463}) {
            for (int yy : new int[]{16, 456}) {
                g.setColor(new Color(0x44372B));
                g.fillOval(xx - 5, yy - 4, 10, 10);
                g.setColor(BRASS);
                g.fillOval(xx - 4, yy - 4, 8, 8);
                g.setColor(new Color(0x76573E));
                g.drawLine(xx - 2, yy + 2, xx + 2, yy - 2);
            }
        }
    }

    /** A closed tray conceals the round's letters until the player starts the clock. */
    private static void paintLid(Graphics2D g) {
        g.setColor(new Color(0x789884));
        g.setStroke(new BasicStroke(1.1f));
        for (int inset : new int[]{43, 47}) g.drawRoundRect(inset, inset, SIDE - 2 * inset,
                SIDE - 2 * inset - 4, 18, 18);
        for (int i = 0; i < 3; i++) {
            AffineTransform saved = g.getTransform();
            g.translate(143 + i * 90, i == 1 ? 190 : 214);
            g.rotate(Math.toRadians((i - 1) * 12));
            paintDie(g, 0, 0, 0, new String[]{"A", "Qu", "E"}[i], false, false);
            g.setTransform(saved);
        }
        g.setFont(LETTER.deriveFont(Font.ITALIC, 31f));
        g.setColor(IVORY);
        center(g, "Ready to roll", 240, 312);
        g.setColor(BRASS);
        g.drawLine(158, 328, 322, 328);
    }

    private static void paintDie(Graphics2D g, int cx, int cy, double angle, String letters,
                                 boolean selected, boolean hovered) {
        AffineTransform saved = g.getTransform();
        g.translate(cx, cy);
        g.rotate(Math.toRadians(angle));
        g.setColor(new Color(0, 15, 16, 130));
        g.fillRoundRect(-44, -39, 92, 90, 23, 23);
        g.setPaint(new GradientPaint(-38, -44, new Color(0xE3C39B), 39, 44, new Color(0x9E7754)));
        g.fillRoundRect(-44, -45, 88, 91, 22, 22);
        g.setPaint(new GradientPaint(-36, -42, selected ? new Color(0x47897A) : new Color(0xFFF6E2),
                30, 39, selected ? new Color(0x23655E) : new Color(0xE4CDA3)));
        g.fillRoundRect(-43, -44, 86, 84, 21, 21);
        g.setStroke(new BasicStroke(selected ? 2.7f : 1.3f));
        g.setColor(selected || hovered ? new Color(0xF8C770) : new Color(0xCCB693));
        g.drawRoundRect(-39, -40, 78, 76, 17, 17);
        String face = letters.equals("QU") ? "Qu" : letters;
        g.setFont(LETTER.deriveFont(face.length() == 2 ? 45f : 55f));
        int baseline = 15;
        g.setColor(selected ? new Color(0x1C4D48) : new Color(0xFFFAE8));
        center(g, face, 0, baseline + 2);
        g.setColor(selected ? new Color(0xFFF0C6) : TEAL.darker());
        center(g, face, 0, baseline);
        if (face.equals("M") || face.equals("W")) g.fillRoundRect(-8, 20, 16, 2, 2, 2);
        g.setTransform(saved);
    }

    /** Links selected dice in order while leaving the letterforms readable. */
    private void paintThread(Graphics2D g) {
        for (int i = 1; i < path.size(); i++) {
            int from = path.get(i - 1), to = path.get(i);
            double dx = x(to) - x(from), dy = y(to) - y(from);
            double length = Math.hypot(dx, dy);
            double ux = dx / length, uy = dy / length;
            double tipX = x(to) - 31 * ux, tipY = y(to) - 31 * uy;
            Path2D link = new Path2D.Double();
            link.moveTo(x(from) + 31 * ux, y(from) + 31 * uy);
            link.lineTo(tipX, tipY);
            g.setStroke(new BasicStroke(6, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.setColor(new Color(0x294F46));
            g.draw(link);
            g.setStroke(new BasicStroke(3));
            g.setColor(new Color(0xFFCC75));
            g.draw(link);
            Path2D arrow = new Path2D.Double();
            arrow.moveTo(tipX + 3 * ux, tipY + 3 * uy);
            arrow.lineTo(tipX - 7 * ux + 4 * uy, tipY - 7 * uy - 4 * ux);
            arrow.lineTo(tipX - 7 * ux - 4 * uy, tipY - 7 * uy + 4 * ux);
            arrow.closePath();
            g.fill(arrow);
        }
    }

    private static void center(Graphics2D g, String text, int x, int baseline) {
        g.drawString(text, x - g.getFontMetrics().stringWidth(text) / 2, baseline);
    }
}
