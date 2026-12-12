package games.launcher;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollBar;
import javax.swing.JScrollPane;
import javax.swing.JSeparator;
import javax.swing.Scrollable;
import javax.swing.plaf.basic.BasicScrollBarUI;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Polygon;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.util.List;

/** The scrolling shelf for the launcher's registered games. */
final class ArcadeLibrary extends JPanel implements Scrollable {
    static final Color BACKGROUND = new Color(0x141729);
    static final Color CREAM = new Color(0xFFF3D9);
    static final Color AQUA = new Color(0x67E4D2);
    static final Color CORAL = new Color(0xFF887E);
    static final Color GOLD = new Color(0xFFCC75);
    static final Font DISPLAY = new Font("Roboto Condensed", Font.BOLD, 28);
    static final Font LABEL = new Font("Roboto", Font.BOLD, 15);

    private final JPanel shelf = new JPanel(new GridBagLayout());
    private final int gameCount;
    private int columns;

    ArcadeLibrary(List<JButton> games) {
        super(new BorderLayout(0, 22));
        gameCount = games.size();
        setBackground(BACKGROUND);
        setBorder(BorderFactory.createEmptyBorder(25, 30, 26, 30));

        JPanel top = new JPanel(new BorderLayout(0, 20));
        top.setOpaque(false);
        top.add(new Marquee(), BorderLayout.NORTH);
        JPanel heading = new JPanel(new BorderLayout(15, 0));
        heading.setOpaque(false);
        JLabel title = new JLabel("Game library");
        title.setFont(DISPLAY.deriveFont(26f));
        title.setForeground(CREAM);
        heading.add(title, BorderLayout.WEST);
        // A line joining the heading and count keeps them readable on wide shelves.
        JPanel rule = new JPanel(new GridBagLayout());
        rule.setOpaque(false);
        JSeparator separator = new JSeparator();
        separator.setForeground(new Color(0x39405B));
        separator.setBackground(BACKGROUND);
        GridBagConstraints line = new GridBagConstraints();
        line.weightx = 1;
        line.fill = GridBagConstraints.HORIZONTAL;
        rule.add(separator, line);
        heading.add(rule, BorderLayout.CENTER);
        JLabel count = new JLabel(games.size() + (games.size() == 1 ? " game" : " games"));
        count.setForeground(new Color(0xB7BDD3));
        count.setFont(LABEL.deriveFont(Font.PLAIN, 14f));
        heading.add(count, BorderLayout.EAST);
        top.add(heading, BorderLayout.CENTER);
        add(top, BorderLayout.NORTH);

        shelf.setOpaque(false);
        games.forEach(shelf::add);
        int slots = Math.max(4, 2 * (games.size() / 2 + 1));
        while (shelf.getComponentCount() < slots) shelf.add(new OpenSlot());
        // Keep the compact vacant row at its natural height on taller displays.
        JPanel shelfContainer = new JPanel(new BorderLayout());
        shelfContainer.setOpaque(false);
        shelfContainer.add(shelf, BorderLayout.NORTH);
        add(shelfContainer, BorderLayout.CENTER);
        arrangeShelf(2);
    }

    /** Keeps all three covers in sight when the window is wide enough for a full row. */
    @Override public void doLayout() {
        int columns = getWidth() < 690 ? 1 : 2;
        if (gameCount >= 3 && getWidth() >= 980) columns = 3;
        arrangeShelf(columns);
        super.doLayout();
    }

    private void arrangeShelf(int newColumns) {
        if (columns == newColumns) return;
        columns = newColumns;
        GridBagLayout layout = (GridBagLayout) shelf.getLayout();
        Component[] slots = shelf.getComponents();
        for (int i = 0; i < slots.length; i++) {
            GridBagConstraints cell = new GridBagConstraints();
            cell.gridx = i % columns;
            cell.gridy = i / columns;
            cell.weightx = 1;
            cell.fill = GridBagConstraints.BOTH;
            cell.insets = new Insets(cell.gridy == 0 ? 0 : 15,
                    cell.gridx == 0 ? 0 : 9, 0, cell.gridx == columns - 1 ? 0 : 9);
            layout.setConstraints(slots[i], cell);
        }
        shelf.revalidate();
    }

    JScrollPane inScrollPane() {
        JScrollPane scroll = new JScrollPane(this, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
                JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setBorder(null);
        scroll.getViewport().setBackground(BACKGROUND);
        JScrollBar bar = scroll.getVerticalScrollBar();
        bar.setUnitIncrement(32);
        bar.setPreferredSize(new Dimension(12, 32));
        bar.setBackground(BACKGROUND);
        bar.setUI(new BasicScrollBarUI() {
            private JButton hiddenArrow() {
                JButton button = new JButton();
                button.setPreferredSize(new Dimension(0, 0));
                return button;
            }
            @Override protected JButton createDecreaseButton(int orientation) { return hiddenArrow(); }
            @Override protected JButton createIncreaseButton(int orientation) { return hiddenArrow(); }
            @Override protected void paintTrack(Graphics g, JComponent c, Rectangle track) {
                g.setColor(BACKGROUND);
                g.fillRect(track.x, track.y, track.width, track.height);
            }
            @Override protected void paintThumb(Graphics source, JComponent c, Rectangle thumb) {
                Graphics2D g = graphics(source);
                g.setColor(isThumbRollover() ? new Color(0x8991A9) : new Color(0x57607B));
                g.fillRoundRect(thumb.x + 2, thumb.y + 2, thumb.width - 4, thumb.height - 4, 8, 8);
                g.dispose();
            }
        });
        return scroll;
    }

    static Graphics2D graphics(Graphics source) {
        Graphics2D g = (Graphics2D) source.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        return g;
    }

    @Override public boolean getScrollableTracksViewportWidth() { return true; }
    @Override public boolean getScrollableTracksViewportHeight() { return false; }
    @Override public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
    @Override public int getScrollableUnitIncrement(Rectangle visible, int orientation, int direction) { return 32; }
    @Override public int getScrollableBlockIncrement(Rectangle visible, int orientation, int direction) {
        return Math.max(32, visible.height - 32);
    }

    private static final class OpenSlot extends JPanel {
        OpenSlot() {
            super(new GridBagLayout());
            setOpaque(false);
            setPreferredSize(new Dimension(280, 84));
            JLabel label = new JLabel("Open slot");
            label.setForeground(new Color(0xA5ACC7));
            label.setFont(LABEL.deriveFont(Font.PLAIN, 16f));
            add(label);
            getAccessibleContext().setAccessibleName("Open slot for a future game");
        }

        @Override protected void paintComponent(Graphics source) {
            Graphics2D g = graphics(source);
            g.setColor(new Color(0x1B2035));
            g.fillRoundRect(1, 1, getWidth() - 2, getHeight() - 2, 16, 16);
            g.setColor(new Color(0x4D5775));
            g.setStroke(new BasicStroke(1, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND, 1, new float[]{5, 5}, 0));
            g.drawRoundRect(1, 1, getWidth() - 3, getHeight() - 3, 16, 16);
            g.dispose();
        }
    }

    /** Painted like a cabinet marquee, with the title kept as native accessible text. */
    private static final class Marquee extends JPanel {
        Marquee() {
            super(new BorderLayout());
            setOpaque(false);
            setPreferredSize(new Dimension(280, 146));
            setBorder(BorderFactory.createEmptyBorder(0, 28, 3, 0));
            JLabel title = new JLabel("Java Games");
            title.setForeground(CREAM);
            title.setFont(DISPLAY.deriveFont(Font.BOLD | Font.ITALIC, 56f));
            add(title, BorderLayout.WEST);
        }

        @Override protected void paintComponent(Graphics source) {
            Graphics2D g = graphics(source);
            int w = getWidth(), h = getHeight();
            g.setClip(new java.awt.geom.RoundRectangle2D.Double(0, 0, w, h, 22, 22));
            g.setPaint(new GradientPaint(0, h, new Color(0x333052), w, 0, new Color(0x303E5D)));
            g.fillRect(0, 0, w, h);
            // Printed dots on the cabinet face, with an unpatterned area under the lettering.
            g.setColor(new Color(0x675D7B));
            for (int y = 7; y < h; y += 12) {
                for (int x = w / 2 + (y % 24 == 7 ? 0 : 6); x < w; x += 12) g.fillOval(x, y, 2, 2);
            }
            g.setColor(GOLD);
            g.fillRoundRect(30, 26, 40, 4, 3, 3);
            g.setColor(CORAL);
            g.fillRoundRect(75, 26, 19, 4, 3, 3);
            g.setColor(AQUA);
            g.fillRoundRect(99, 26, 9, 4, 3, 3);
            // The racing stripes stop short of the title on a narrow window.
            if (w >= 500) {
                g.translate(w - 250, 0);
                int stripe = 0;
                for (Color ink : new Color[]{AQUA, GOLD, CORAL}) {
                    int x = stripe++ * 30;
                    g.setColor(ink);
                    g.fillPolygon(new int[]{x, x + 22, x + 98, x + 76}, new int[]{h, h, 0, 0}, 4);
                }
                paintJoystick(g);
            }
            g.dispose();
        }

        private void paintJoystick(Graphics2D g) {
            Color outline = new Color(0x17192D);
            Polygon base = new Polygon(new int[]{79, 148, 217, 149}, new int[]{90, 65, 90, 117}, 4);
            Polygon front = new Polygon(new int[]{79, 149, 217, 217, 149, 79}, new int[]{90, 117, 90, 102, 130, 103}, 6);
            g.setStroke(new BasicStroke(3.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.setColor(new Color(0x5489AE));
            g.fill(front);
            g.setColor(outline);
            g.draw(front);
            g.setColor(new Color(0xFDDAA0));
            g.fill(base);
            g.setColor(outline);
            g.draw(base);
            g.fillOval(115, 83, 22, 9);
            g.setStroke(new BasicStroke(11, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.drawLine(126, 85, 117, 55);
            g.setStroke(new BasicStroke(5, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.setColor(CREAM);
            g.drawLine(125, 83, 118, 58);
            g.setColor(outline);
            g.fillOval(94, 18, 46, 46);
            g.setColor(CORAL);
            g.fillOval(97, 21, 40, 40);
            g.setColor(new Color(0xFFD1AA));
            g.fillOval(104, 27, 12, 8);
            g.setColor(outline);
            g.fillOval(161, 84, 22, 13);
            g.setColor(new Color(0x24AFAB));
            g.fillOval(163, 83, 18, 10);
            g.setColor(AQUA);
            g.fillOval(165, 83, 14, 6);
        }
    }
}
