package games.towerdefense;

import javax.imageio.ImageIO;
import javax.swing.AbstractAction;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.RenderingHints;
import java.awt.event.ActionEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.net.URL;

/** The glasshouse painting, live route, and cell-relative animated sprites. */
final class GardenMap extends JPanel {
    private static final BufferedImage BACKDROP = loadBackdrop();
    private final TowerDefenseGame game;
    private int hover = -1;

    GardenMap(TowerDefenseGame game) {
        this.game = game;
        setBackground(GlasshouseArt.INK);
        setFocusable(true);
        getAccessibleContext().setAccessibleName("Glasshouse planting grid");
        getAccessibleContext().setAccessibleDescription("Use the arrow keys to select a paving stone and Space to plant or sell.");
        setCursor(Cursor.getPredefinedCursor(Cursor.CROSSHAIR_CURSOR));
        MouseAdapter mouse = new MouseAdapter() {
            @Override public void mouseMoved(MouseEvent event) {
                hover = cellAt(event.getPoint());
                repaint();
            }
            @Override public void mouseExited(MouseEvent event) { hover = -1; repaint(); }
            @Override public void mousePressed(MouseEvent event) {
                if (event.getButton() != MouseEvent.BUTTON1) return;
                requestFocusInWindow();
                hover = cellAt(event.getPoint());
                if (hover >= 0) game.useCell(hover);
            }
        };
        addMouseListener(mouse);
        addMouseMotionListener(mouse);
        bind("LEFT", () -> shift(-1, 0));
        bind("RIGHT", () -> shift(1, 0));
        bind("UP", () -> shift(0, -1));
        bind("DOWN", () -> shift(0, 1));
        bind("SPACE", this::activateSelection);
        bind("ENTER", this::activateSelection);
    }

    private void activateSelection() {
        if (hover < 0) shift(0, 0);
        game.useCell(hover);
    }

    private void shift(int dx, int dy) {
        if (hover < 0) hover = Glasshouse.GATE + 1;
        else {
            int x = Math.clamp(hover % Glasshouse.COLS + dx, 0, Glasshouse.COLS - 1);
            int y = Math.clamp(hover / Glasshouse.COLS + dy, 0, Glasshouse.ROWS - 1);
            hover = y * Glasshouse.COLS + x;
        }
        repaint();
    }

    private void bind(String key, Runnable action) {
        getInputMap().put(KeyStroke.getKeyStroke(key), key);
        getActionMap().put(key, new AbstractAction() {
            @Override public void actionPerformed(ActionEvent event) { action.run(); }
        });
    }

    private static BufferedImage loadBackdrop() {
        URL url = GardenMap.class.getResource("/towerdefense/conservatory.png");
        if (url == null) throw new IllegalStateException("Missing glasshouse painting");
        try { return ImageIO.read(url); }
        catch (IOException e) { throw new IllegalStateException("Cannot open glasshouse painting", e); }
    }

    private double cellSize() {
        return Math.max(1, Math.min((getWidth() - 20.0) / Glasshouse.COLS, (getHeight() - 20.0) / Glasshouse.ROWS));
    }

    Point center(int cell) {
        double size = cellSize();
        return new Point((int) Math.round((getWidth() - size * Glasshouse.COLS) / 2 + Glasshouse.cx(cell) * size),
                (int) Math.round((getHeight() - size * Glasshouse.ROWS) / 2 + Glasshouse.cy(cell) * size));
    }

    private int cellAt(Point point) {
        double size = cellSize();
        int x = (int) Math.floor((point.x - (getWidth() - size * Glasshouse.COLS) / 2) / size);
        int y = (int) Math.floor((point.y - (getHeight() - size * Glasshouse.ROWS) / 2) / size);
        return x < 0 || x >= Glasshouse.COLS || y < 0 || y >= Glasshouse.ROWS ? -1 : y * Glasshouse.COLS + x;
    }

    @Override protected void paintComponent(Graphics source) {
        super.paintComponent(source);
        Graphics2D g = (Graphics2D) source.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        double cell = cellSize(), w = Glasshouse.COLS * cell, h = Glasshouse.ROWS * cell;
        g.translate((getWidth() - w) / 2, (getHeight() - h) / 2);
        g.setColor(new Color(0x7D7F60));
        g.draw(new Rectangle2D.Double(-2, -2, w + 4, h + 4));
        g.clip(new Rectangle2D.Double(0, 0, w, h));
        double scale = Math.max(w / BACKDROP.getWidth(), h / BACKDROP.getHeight());
        int artW = (int) Math.ceil(BACKDROP.getWidth() * scale), artH = (int) Math.ceil(BACKDROP.getHeight() * scale);
        g.drawImage(BACKDROP, (int) ((w - artW) / 2), (int) ((h - artH) / 2), artW, artH, null);
        g.setPaint(new GradientPaint(0, 0, new Color(7, 27, 29, 85), (float) w, (float) h, new Color(7, 27, 29, 110)));
        g.fill(new Rectangle2D.Double(0, 0, w, h));
        g.scale(cell, cell);
        Glasshouse world = game.world;
        paintFloor(g);
        paintRoute(g, world);
        for (int at = 0; at < Glasshouse.CELLS; at++) {
            if (!world.planters[at] && world.towers[at] == null && at != Glasshouse.GATE && at != Glasshouse.HEART) continue;
            Graphics2D sprite = sprite(g, Glasshouse.cx(at), Glasshouse.cy(at));
            if (world.planters[at]) GlasshouseArt.planter(sprite, at);
            else if (at == Glasshouse.GATE) GlasshouseArt.gate(sprite);
            else if (at == Glasshouse.HEART) GlasshouseArt.heart(sprite, world.heartPulse);
            else GlasshouseArt.plant(sprite, world.towers[at].plant, world.towers[at].angle);
            sprite.dispose();
        }
        if (hover >= 0 && !world.paused && !world.finished()) paintSelection(g, world);
        for (Glasshouse.Beetle beetle : world.beetles) {
            Graphics2D sprite = sprite(g, beetle.x(), beetle.y());
            GlasshouseArt.beetle(sprite, beetle);
            sprite.dispose();
            if (beetle.hp < beetle.maxHp) {
                g.setColor(GlasshouseArt.INK);
                g.fill(new Rectangle2D.Double(beetle.x() - .26, beetle.y() - .36, .52, .055));
                g.setColor(GlasshouseArt.GOLD);
                g.fill(new Rectangle2D.Double(beetle.x() - .26, beetle.y() - .36, .52 * beetle.hp / beetle.maxHp, .055));
            }
        }
        paintFire(g, world);
        g.dispose();
        if (world.paused || world.finished()) {
            String text = world.paused ? "Wave paused" : world.phase == Glasshouse.Phase.WON ? "The Heartbloom is safe" : "The glasshouse fell";
            Graphics2D banner = (Graphics2D) source.create();
            banner.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            banner.setFont(new Font("Georgia", Font.BOLD, 26));
            FontMetrics fm = banner.getFontMetrics();
            int boxW = fm.stringWidth(text) + 48, boxH = 64, x = (getWidth() - boxW) / 2, y = (getHeight() - boxH) / 2;
            banner.setColor(new Color(11, 32, 32, 241));
            banner.fillRoundRect(x, y, boxW, boxH, 10, 10);
            banner.setColor(GlasshouseArt.BRASS);
            banner.drawRoundRect(x, y, boxW, boxH, 10, 10);
            banner.setColor(new Color(0xFFF1CD));
            banner.drawString(text, x + 24, y + 40);
            banner.dispose();
        }
    }

    private static Graphics2D sprite(Graphics2D source, double x, double y) {
        Graphics2D g = (Graphics2D) source.create();
        g.translate(x, y);
        g.scale(.01, .01);
        return g;
    }

    private static void paintFloor(Graphics2D g) {
        g.setStroke(new BasicStroke(.015f));
        for (int y = 0; y < Glasshouse.ROWS; y++) {
            for (int x = 0; x < Glasshouse.COLS; x++) {
                g.setColor(new Color(115, 168, 128, (x + y) % 2 == 0 ? 31 : 16));
                g.fill(new Rectangle2D.Double(x + .02, y + .02, .96, .96));
                g.setColor(new Color(158, 190, 155, 90));
                g.draw(new Rectangle2D.Double(x + .015, y + .015, .97, .97));
            }
        }
    }

    private static void paintRoute(Graphics2D g, Glasshouse world) {
        Path2D path = new Path2D.Double();
        int at = Glasshouse.GATE;
        path.moveTo(Glasshouse.cx(at), Glasshouse.cy(at));
        while (at != Glasshouse.HEART) {
            at = world.nextCell(at);
            path.lineTo(Glasshouse.cx(at), Glasshouse.cy(at));
        }
        g.setStroke(new BasicStroke(.26f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(new Color(13, 31, 30, 155));
        g.draw(path);
        g.setStroke(new BasicStroke(.055f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 10,
                new float[]{.04f, .24f}, (float) ((.28 - world.time * .21 % .28) % .28)));
        g.setColor(new Color(0xC6D6A3));
        g.draw(path);
    }

    private void paintSelection(Graphics2D g, Glasshouse world) {
        boolean valid = game.selling ? world.towers[hover] != null : world.placementIssue(hover, game.selected) == null;
        Color color = valid ? GlasshouseArt.MINT : new Color(0xFD9B7C);
        g.setColor(new Color(color.getRed(), color.getGreen(), color.getBlue(), 65));
        g.fill(new Rectangle2D.Double(hover % Glasshouse.COLS, hover / Glasshouse.COLS, 1, 1));
        g.setColor(color);
        g.setStroke(new BasicStroke(.035f));
        g.draw(new Rectangle2D.Double(hover % Glasshouse.COLS + .04, hover / Glasshouse.COLS + .04, .92, .92));
        if (valid && !game.selling) {
            double r = game.selected.range;
            g.setColor(new Color(172, 232, 193, 105));
            g.setStroke(new BasicStroke(.022f));
            g.draw(new Ellipse2D.Double(Glasshouse.cx(hover) - r, Glasshouse.cy(hover) - r, r * 2, r * 2));
        }
    }

    private static void paintFire(Graphics2D g, Glasshouse world) {
        for (Glasshouse.Shot shot : world.shots) {
            Graphics2D sprite = sprite(g, shot.x, shot.y);
            Color color = GlasshouseArt.color(shot.plant);
            GlasshouseArt.glow(sprite, 0, 0, 16, color, 200);
            GlasshouseArt.line(sprite, 4, color);
            sprite.drawLine((int) (-shot.dx * 23), (int) (-shot.dy * 23), 0, 0);
            sprite.setColor(Color.WHITE);
            sprite.fillOval(-3, -3, 6, 6);
            sprite.dispose();
        }
        for (Glasshouse.Impact impact : world.impacts) {
            double t = impact.age / Glasshouse.Impact.DURATION;
            double radius = (.08 + .85 * t) * (impact.plant == Glasshouse.Plant.SUN ? 1.15 : .47);
            Color c = GlasshouseArt.color(impact.plant);
            GlasshouseArt.glow(g, impact.x, impact.y, radius, c, (int) (175 * (1 - t)));
            g.setColor(new Color(c.getRed(), c.getGreen(), c.getBlue(), (int) (220 * (1 - t))));
            g.setStroke(new BasicStroke(.045f));
            g.draw(new Ellipse2D.Double(impact.x - radius, impact.y - radius, 2 * radius, 2 * radius));
            for (int i = 0; i < 6; i++) {
                double angle = i * Math.PI / 3 + .3;
                g.fill(new Ellipse2D.Double(impact.x + radius * Math.cos(angle) - .03,
                        impact.y + radius * Math.sin(angle) - .03, .06, .06));
            }
        }
    }
}
