package games.towerdefense;

import games.graphics.WindowedSession;

import javax.swing.AbstractButton;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JToggleButton;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.Rectangle;
import java.awt.RenderingHints;

/** Glasshouse Guard, a maze-building tower defense game rendered with Java 2D. */
public final class TowerDefenseGame extends JPanel {
    private static final Color FIELD = new Color(0x102728), PANEL = new Color(0x193534);
    private static final Color CREAM = new Color(0xF8EDD2), SOFT = new Color(0xB2C9B8);
    private static final Color EDGE = new Color(0x48655C);
    private static final Font LABEL = new Font("Roboto", Font.BOLD, 14);
    private static final int FRAME_MS = 16;
    private static final String OPENING = "Plant a defense, then send the first wave.";

    Glasshouse world = new Glasshouse();
    Glasshouse.Plant selected = Glasshouse.Plant.THORN;
    boolean selling;
    final GardenMap map = new GardenMap(this);
    final JButton send = button("Send wave", true), pause = button("Pause", false), reset = button("New game", false);
    final JToggleButton sell = new JToggleButton("Uproot · 50% refund");
    final PlantButton[] seeds = new PlantButton[Glasshouse.Plant.values().length];
    final JLabel feedback = text(OPENING, SOFT, LABEL.deriveFont(Font.PLAIN, 14f));
    private final JLabel wave = stat(), health = stat(), dew = stat();
    private final Timer timer;
    private long lastFrame;

    /** Opens the game owned by its dashboard process. */
    public static void start() {
        WindowedSession.requireInteractive();
        SwingUtilities.invokeLater(() -> {
            JFrame frame = new JFrame("Glasshouse Guard · Tower Defense");
            frame.setIconImage(new ImageIcon(TowerDefenseGame.class.getResource("/arcade/java-games.png")).getImage());
            frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
            frame.setContentPane(new TowerDefenseGame());
            frame.pack();
            Rectangle screen = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
            frame.setMinimumSize(new Dimension(Math.min(750, screen.width), Math.min(550, screen.height)));
            frame.setSize(Math.min(frame.getWidth(), screen.width), Math.min(frame.getHeight(), screen.height));
            frame.setLocationRelativeTo(null);
            frame.setVisible(true);
        });
    }

    TowerDefenseGame() {
        super(new BorderLayout(12, 9));
        setBackground(FIELD);
        setPreferredSize(new Dimension(1040, 654));
        setBorder(BorderFactory.createEmptyBorder(17, 16, 12, 16));
        JPanel header = clear(new BorderLayout(10, 0));
        JPanel title = clear(new BorderLayout());
        title.add(text("Glasshouse Guard", CREAM, new Font("Georgia", Font.BOLD, 32)), BorderLayout.CENTER);
        title.add(text("Protect the Heartbloom from six waves of clockwork beetles.", SOFT, LABEL.deriveFont(Font.PLAIN)),
                BorderLayout.SOUTH);
        header.add(title, BorderLayout.WEST);
        JPanel stats = clear(new FlowLayout(FlowLayout.RIGHT, 8, 6));
        stats.add(statBlock("WAVE", wave));
        stats.add(statBlock("HEART", health));
        stats.add(statBlock("DEW", dew));
        header.add(stats, BorderLayout.EAST);
        add(header, BorderLayout.NORTH);
        add(map, BorderLayout.CENTER);
        add(catalogue(), BorderLayout.EAST);
        JPanel foot = clear(new BorderLayout(10, 0));
        foot.add(feedback, BorderLayout.CENTER);
        foot.add(reset, BorderLayout.EAST);
        add(foot, BorderLayout.SOUTH);

        send.addActionListener(event -> {
            world.sendWave();
            feedback.setText("The gate is open. You can plant during a wave.");
            updateHud();
        });
        pause.addActionListener(event -> {
            world.togglePause();
            feedback.setText(world.paused ? "Resume to continue the defense." : "The swarm is moving.");
            updateHud();
        });
        reset.addActionListener(event -> {
            world = new Glasshouse();
            updateHud();
            seeds[0].doClick(0);
            feedback.setText(OPENING);
            updateHud();
        });
        timer = new Timer(FRAME_MS, event -> frame());
        updateHud();
    }

    private JPanel catalogue() {
        JPanel tray = new JPanel();
        tray.setBackground(PANEL);
        tray.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(EDGE),
                BorderFactory.createEmptyBorder(11, 12, 12, 12)));
        tray.setPreferredSize(new Dimension(202, 430));
        tray.setLayout(new BoxLayout(tray, BoxLayout.Y_AXIS));
        JLabel title = text("Plant defenses", CREAM, new Font("Georgia", Font.BOLD, 19));
        title.setAlignmentX(LEFT_ALIGNMENT);
        tray.add(title);
        tray.add(Box.createVerticalStrut(10));
        ButtonGroup tools = new ButtonGroup();
        for (Glasshouse.Plant plant : Glasshouse.Plant.values()) {
            PlantButton seed = new PlantButton(plant);
            seeds[plant.ordinal()] = seed;
            seed.setSelected(plant == selected);
            seed.addActionListener(event -> {
                selected = plant;
                selling = false;
                feedback.setText("Click an open tile to plant " + plant.name + " for " + plant.cost + " dew.");
                map.repaint();
            });
            tools.add(seed);
            tray.add(seed);
            tray.add(Box.createVerticalStrut(5));
        }
        styleButton(sell, false);
        tools.add(sell);
        sell.addActionListener(event -> {
            selling = true;
            feedback.setText("Click a planted tower to recover half its cost.");
            map.repaint();
        });
        stretch(sell);
        tray.add(sell);
        tray.add(Box.createVerticalGlue());
        tray.add(Box.createVerticalStrut(10));
        stretch(send);
        stretch(pause);
        tray.add(send);
        tray.add(Box.createVerticalStrut(4));
        tray.add(pause);
        return tray;
    }

    void useCell(int cell) {
        if (world.paused || world.finished()) return;
        if (selling) {
            feedback.setText(world.sell(cell) ? "Plant uprooted. Its tile is open again." : "Select a planted tower to uproot.");
        } else {
            String issue = world.plant(cell, selected);
            feedback.setText(issue == null ? selected.name + " planted. The dotted trail shows the current route." : issue);
        }
        updateHud();
    }

    @Override public void addNotify() {
        super.addNotify();
        lastFrame = System.nanoTime();
        timer.start();
    }

    @Override public void removeNotify() {
        timer.stop();
        super.removeNotify();
    }

    private void frame() {
        long now = System.nanoTime();
        double dt = Math.min(.15, (now - lastFrame) / 1_000_000_000.0);
        lastFrame = now;
        if (!world.paused && (world.phase == Glasshouse.Phase.WAVE || !world.impacts.isEmpty() || world.heartPulse > 0))
            advance(dt);
    }

    /** The headless exercise supplies elapsed intervals to the same frame path as the Swing timer. */
    void advance(double seconds) {
        Glasshouse.Phase old = world.phase;
        world.advance(seconds);
        if (world.phase != old) {
            String message = switch (world.phase) {
                case BUILD -> "Wave cleared. Spend your dew and send the next wave when ready.";
                case WON -> "The final swarm is gone. The glasshouse is yours.";
                case LOST -> "The Heartbloom has fallen. Start a new game to rebuild.";
                case WAVE -> "The swarm is advancing.";
            };
            feedback.setText(message);
        }
        updateHud();
    }

    private void updateHud() {
        wave.setText(world.wave + " / " + Glasshouse.WAVES);
        health.setText(Integer.toString(world.health));
        dew.setText(Integer.toString(world.dew));
        send.setEnabled(world.phase == Glasshouse.Phase.BUILD);
        send.setText(switch (world.phase) {
            case BUILD -> "Send wave " + (world.wave + 1);
            case WAVE -> "Wave " + world.wave + " in progress";
            case WON -> "Waves complete";
            case LOST -> "Defense ended";
        });
        pause.setEnabled(world.phase == Glasshouse.Phase.WAVE);
        pause.setText(world.paused ? "Resume" : "Pause");
        boolean canBuild = !world.paused && !world.finished();
        for (PlantButton seed : seeds) seed.setEnabled(canBuild);
        sell.setEnabled(canBuild);
        map.repaint();
    }

    private static JPanel clear(java.awt.LayoutManager layout) {
        JPanel panel = new JPanel(layout);
        panel.setOpaque(false);
        return panel;
    }

    private static JLabel text(String value, Color color, Font font) {
        JLabel label = new JLabel(value);
        label.setFont(font);
        label.setForeground(color);
        return label;
    }

    private static JLabel stat() { return text("", CREAM, LABEL.deriveFont(20f)); }

    private static JPanel statBlock(String name, JLabel value) {
        JPanel panel = clear(new BorderLayout());
        panel.setBorder(BorderFactory.createEmptyBorder(0, 10, 0, 2));
        panel.add(text(name, GlasshouseArt.BRASS, LABEL.deriveFont(10f)), BorderLayout.NORTH);
        panel.add(value, BorderLayout.CENTER);
        panel.setPreferredSize(new Dimension(75, 46));
        return panel;
    }

    private static void stretch(AbstractButton b) {
        b.setAlignmentX(LEFT_ALIGNMENT);
        b.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
    }

    private static JButton button(String name, boolean primary) {
        JButton button = new JButton(name);
        styleButton(button, primary);
        return button;
    }

    private static void styleButton(AbstractButton b, boolean primary) {
        b.setFont(LABEL);
        b.setBackground(primary ? GlasshouseArt.MINT : new Color(0x31504B));
        b.setForeground(primary ? FIELD : CREAM);
        b.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(EDGE),
                BorderFactory.createEmptyBorder(6, 10, 6, 10)));
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
    }

    /** Seed packet selector with the same plant portrait used by towers on the paving stones. */
    static final class PlantButton extends JToggleButton {
        private final Glasshouse.Plant plant;
        PlantButton(Glasshouse.Plant plant) {
            super(plant.name);
            this.plant = plant;
            setOpaque(false);
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setAlignmentX(LEFT_ALIGNMENT);
            setPreferredSize(new Dimension(171, 65));
            setMaximumSize(new Dimension(Integer.MAX_VALUE, 65));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            getAccessibleContext().setAccessibleDescription(plant.ability + ", costs " + plant.cost + " dew.");
        }

        @Override protected void paintComponent(Graphics source) {
            Graphics2D g = (Graphics2D) source.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int w = getWidth(), h = getHeight();
            Color ink = GlasshouseArt.color(plant);
            g.setPaint(new GradientPaint(0, 0, isSelected() ? new Color(0x3F6655) : new Color(0x284644),
                    w, h, new Color(0x183634)));
            g.fillRoundRect(0, 0, w - 1, h - 1, 10, 10);
            g.setColor(isSelected() || hasFocus() ? ink : EDGE);
            g.drawRoundRect(0, 0, w - 1, h - 1, 10, 10);
            if (hasFocus()) g.drawRoundRect(2, 2, w - 5, h - 5, 9, 9);
            Graphics2D icon = (Graphics2D) g.create();
            icon.translate(23, h / 2.0);
            icon.scale(.50, .50);
            GlasshouseArt.plant(icon, plant, -.9);
            icon.dispose();
            g.setColor(CREAM);
            g.setFont(LABEL);
            g.drawString(plant.name, 47, h / 2 - 10);
            g.setFont(LABEL.deriveFont(Font.PLAIN, 12f));
            g.setColor(SOFT);
            g.drawString(plant.ability, 47, h / 2 + 5);
            g.setColor(ink);
            g.drawString(plant.cost + " dew", 47, h / 2 + 21);
            if (!isEnabled()) {
                g.setColor(new Color(13, 32, 31, 110));
                g.fillRoundRect(0, 0, w - 1, h - 1, 10, 10);
            }
            g.dispose();
        }
    }
}
