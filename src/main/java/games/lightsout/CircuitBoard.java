package games.lightsout;

import javax.swing.JButton;
import javax.swing.JPanel;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.geom.Path2D;
import java.util.function.IntConsumer;

/** A painted switchboard with a native, keyboard-operable button beneath each lamp. */
final class CircuitBoard extends JPanel {
    private static final int MARGIN = 15;
    private static final int CELL = 100;
    private static final Color DARK = new Color(0x092125);
    private static final Color BRASS = new Color(0xAD8050);
    private static final Color PALE = new Color(0xFFF0AE);
    private static final Path2D GLASS = bulbGlass();

    private final IntConsumer press;
    private Circuit circuit;

    CircuitBoard(IntConsumer press) {
        super(null);
        this.press = press;
        setOpaque(false);
    }

    /** Sets up one focusable switch per bulb. Wires and lamps share the same row-major indices. */
    void setCircuit(Circuit circuit) {
        this.circuit = circuit;
        removeAll();
        for (int bulb = 0; bulb < circuit.size() * circuit.size(); bulb++) {
            int index = bulb;
            LampSwitch button = new LampSwitch();
            button.addActionListener(event -> press.accept(index));
            add(button);
        }
        updateSwitches();
        revalidate();
    }

    void updateSwitches() {
        boolean complete = circuit.isSolved();
        for (int bulb = 0; bulb < getComponentCount(); bulb++) {
            LampSwitch button = (LampSwitch) getComponent(bulb);
            button.lit = circuit.isLit(bulb);
            button.setEnabled(!complete);
            button.getAccessibleContext().setAccessibleName("Bulb at row " + (bulb / circuit.size() + 1)
                    + ", column " + (bulb % circuit.size() + 1) + (button.lit ? ", on" : ", off"));
        }
        repaint();
    }

    /** Maps the 100-unit cells to the largest centered square that fits the cabinet. */
    private double scale() {
        int side = Math.min(getWidth(), getHeight()) - 2 * MARGIN;
        return Math.max(1, side) / (double) (CELL * circuit.size());
    }

    @Override public void doLayout() {
        if (circuit == null) return;
        double scale = scale();
        double side = CELL * circuit.size() * scale;
        for (int bulb = 0; bulb < getComponentCount(); bulb++) {
            double x = (getWidth() - side) / 2 + (centerX(bulb) - 22) * scale;
            double y = (getHeight() - side) / 2 + (centerY(bulb) + 14) * scale;
            getComponent(bulb).setBounds((int) Math.round(x), (int) Math.round(y),
                    (int) Math.round(44 * scale), (int) Math.round(30 * scale));
        }
    }

    private int centerX(int bulb) { return CELL * (bulb % circuit.size()) + CELL / 2; }
    private int centerY(int bulb) { return CELL * (bulb / circuit.size()) + CELL / 2; }

    @Override protected void paintComponent(Graphics source) {
        super.paintComponent(source);
        if (circuit == null) return;
        Graphics2D g = graphics(source);
        int width = getWidth(), height = getHeight();
        g.setPaint(new GradientPaint(0, 0, new Color(0x23494A), width, height, new Color(0x102E32)));
        g.fillRoundRect(0, 0, width, height, 18, 18);
        g.setColor(new Color(0x557671));
        g.drawRoundRect(1, 1, width - 3, height - 3, 18, 18);
        g.setColor(new Color(0x47706C));
        for (int y = 12; y < height - 7; y += 14) {
            for (int x = 12; x < width - 7; x += 14) g.fillRect(x, y, 1, 1);
        }
        for (int x : new int[]{12, width - 13}) {
            for (int y : new int[]{12, height - 13}) screw(g, x, y);
        }
        double scale = scale(), side = CELL * circuit.size() * scale;
        g.translate((width - side) / 2, (height - side) / 2);
        g.scale(scale, scale);
        for (Circuit.Wire wire : circuit.wires()) paintWire(g, wire);
        for (int bulb = 0; bulb < getComponentCount(); bulb++) {
            Graphics2D lamp = (Graphics2D) g.create();
            lamp.translate(centerX(bulb), centerY(bulb));
            paintLamp(lamp, circuit.isLit(bulb));
            lamp.dispose();
        }
        g.dispose();
    }

    /** Runs vertical leads beside the toggle plate so their endpoints are visible. */
    private void paintWire(Graphics2D g, Circuit.Wire wire) {
        int a = wire.first(), b = wire.second();
        int x = centerX(a), y = centerY(a) + 4, endX = centerX(b), endY = centerY(b) + 4;
        Path2D path = new Path2D.Double();
        if (x == endX) {
            int top = Math.min(y, endY), bottom = Math.max(y, endY);
            path.moveTo(x, top);
            path.lineTo(x + 23, top + 16);
            path.lineTo(x + 23, top + 41);
            path.lineTo(x, bottom - 27);
            path.lineTo(x, bottom);
        } else {
            int terminal = Integer.signum(endX - x) * 14;
            path.moveTo(x + terminal, y);
            path.lineTo(endX - terminal, endY);
        }
        boolean live = circuit.isLit(a) && circuit.isLit(b);
        if (live) {
            g.setColor(new Color(255, 181, 53, 45));
            g.setStroke(stroke(10));
            g.draw(path);
        }
        g.setColor(DARK);
        g.setStroke(stroke(5));
        g.draw(path);
        g.setColor(live ? new Color(0xFFBB5E) : new Color(0xBC9070));
        g.setStroke(stroke(3));
        g.draw(path);
        if (live) {
            g.setColor(PALE);
            g.setStroke(stroke(1));
            g.draw(path);
        }
    }

    /** A single reusable outline keeps the illuminated and cool glass silhouettes identical. */
    private static Path2D bulbGlass() {
        Path2D glass = new Path2D.Double();
        glass.moveTo(-8, 0);
        glass.curveTo(-9, -9, -19, -13, -19, -24);
        glass.curveTo(-19, -46, 19, -46, 19, -24);
        glass.curveTo(19, -13, 9, -9, 8, 0);
        glass.closePath();
        return glass;
    }

    private static void paintLamp(Graphics2D g, boolean lit) {
        if (lit) {
            g.setPaint(new RadialGradientPaint(0, -20, 37, new float[]{0, .55f, 1},
                    new Color[]{new Color(255, 207, 104, 185), new Color(255, 192, 66, 85), new Color(255, 189, 62, 0)}));
            g.fillOval(-37, -57, 74, 74);
        }
        g.setColor(DARK);
        g.fillRoundRect(-15, -1, 30, 14, 10, 10);
        g.setPaint(new GradientPaint(-10, -37, lit ? new Color(0xFFEEB2) : new Color(0x739A9A),
                12, -5, lit ? new Color(0xE8A342) : new Color(0x25464E)));
        g.fill(GLASS);
        g.setStroke(stroke(1.7f));
        g.setColor(lit ? PALE : new Color(0xA3BEB7));
        g.draw(GLASS);
        g.drawArc(-14, -35, 21, 22, 105, 56);

        g.setColor(lit ? new Color(0x986336) : new Color(0x20393E));
        g.drawLine(-4, 0, -7, -20);
        g.drawLine(4, 0, 7, -20);
        g.setColor(lit ? new Color(0xFFFCDF) : new Color(0xBDAB85));
        g.setStroke(stroke(lit ? 2.2f : 1.3f));
        g.drawPolyline(new int[]{-7, -4, -1, 2, 5, 7}, new int[]{-20, -16, -22, -16, -21, -20}, 6);
        g.setPaint(new GradientPaint(-10, 0, new Color(0x87694B), 8, 6, new Color(0xE0B575)));
        g.fillRoundRect(-10, -1, 20, 11, 4, 4);
        g.setStroke(stroke(1.4f));
        g.setColor(new Color(0x76583D));
        g.drawLine(-8, 3, 8, 1);
        g.drawLine(-8, 7, 8, 5);
    }

    private static BasicStroke stroke(float width) {
        return new BasicStroke(width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
    }

    private static Graphics2D graphics(Graphics source) {
        Graphics2D g = (Graphics2D) source.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        return g;
    }

    private static void screw(Graphics2D g, int x, int y) {
        g.setColor(DARK);
        g.fillOval(x - 4, y - 3, 8, 8);
        g.setColor(BRASS);
        g.fillOval(x - 3, y - 3, 6, 6);
        g.setColor(DARK);
        g.drawLine(x - 2, y + 1, x + 1, y - 2);
    }

    /** A brass toggle whose entire mounting plate responds to a click or Space. */
    private static final class LampSwitch extends JButton {
        private boolean lit;

        LampSwitch() {
            setOpaque(false);
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setRolloverEnabled(true);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        }

        @Override protected void paintComponent(Graphics source) {
            Graphics2D g = graphics(source);
            g.scale(getWidth() / 44.0, getHeight() / 30.0);
            g.setColor(DARK);
            g.fillRoundRect(3, 3, 38, 25, 7, 7);
            g.setPaint(new GradientPaint(4, 4, new Color(0xC7A375), 37, 25, new Color(0x836C53)));
            g.fillRoundRect(4, 3, 36, 22, 6, 6);
            g.setColor(hasFocus() || getModel().isRollover() ? PALE : new Color(0xD8BA91));
            g.setStroke(stroke(hasFocus() ? 3 : 1));
            g.drawRoundRect(4, 3, 36, 22, 6, 6);
            g.setColor(DARK);
            g.fillOval(16, 8, 12, 12);
            g.fillOval(8, 13, 2, 2);
            g.fillOval(34, 13, 2, 2);
            int tipY = getModel().isPressed() ? 14 : lit ? 7 : 21;
            g.setStroke(stroke(5));
            g.setColor(DARK);
            g.drawLine(22, 14, 22, tipY);
            g.setStroke(stroke(3));
            g.setColor(lit ? PALE : new Color(0xC6D3CA));
            g.drawLine(22, 14, 22, tipY);
            g.dispose();
        }
    }
}
