package games.launcher;

import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.KeyStroke;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.RoundRectangle2D;
import java.net.URL;

/** A native Swing button painted as a game cartridge. */
final class GameTile extends JButton {
    private static final Color[] ACCENTS = {ArcadeLibrary.AQUA, ArcadeLibrary.CORAL, ArcadeLibrary.GOLD};
    private static final Color INK = new Color(0x17192C);
    private final String title;
    private final Image cover;
    private final Color accent;

    GameTile(String title, String resource, int index) {
        super(title);
        this.title = title;
        URL url = GameTile.class.getResource(resource);
        cover = url == null ? null : new ImageIcon(url).getImage();
        accent = ACCENTS[index % ACCENTS.length];
        setPreferredSize(new Dimension(280, 284));
        setOpaque(false);
        setContentAreaFilled(false);
        setBorderPainted(false);
        setFocusPainted(false);
        setRolloverEnabled(true);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        setFont(ArcadeLibrary.DISPLAY.deriveFont(30f));
        getAccessibleContext().setAccessibleDescription("Launch " + title);
        getInputMap().put(KeyStroke.getKeyStroke("pressed ENTER"), "pressed");
        getInputMap().put(KeyStroke.getKeyStroke("released ENTER"), "released");
    }

    @Override protected void paintComponent(Graphics source) {
        Graphics2D g = ArcadeLibrary.graphics(source);
        int w = getWidth(), h = getHeight();
        int footerY = h - 68;
        boolean highlighted = isEnabled() && (getModel().isRollover() || hasFocus());
        Shape card = new RoundRectangle2D.Float(2, 2, w - 4, h - 4, 20, 20);
        g.setColor(new Color(0x252A42));
        g.fill(card);
        Shape originalClip = g.getClip();
        g.clip(card);
        if (cover != null) {
            int sourceWidth = cover.getWidth(this);
            int sourceHeight = cover.getHeight(this);
            double scale = Math.max((double) w / sourceWidth, (double) footerY / sourceHeight);
            int drawWidth = (int) Math.ceil(sourceWidth * scale);
            int drawHeight = (int) Math.ceil(sourceHeight * scale);
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.drawImage(cover, (w - drawWidth) / 2, (footerY - drawHeight) / 2, drawWidth, drawHeight, this);
        }
        if (!isEnabled() || getModel().isPressed()) {
            g.setColor(new Color(14, 14, 35, 95));
            g.fillRect(0, 0, w, footerY);
        }
        g.setColor(highlighted ? new Color(0x343952) : new Color(0x25293F));
        g.fillRect(0, footerY, w, h - footerY);
        g.setColor(accent);
        g.fillRect(0, footerY, w, 3);
        g.setClip(originalClip);
        g.setStroke(new BasicStroke(hasFocus() ? 3.5f : 1.5f));
        g.setColor(highlighted ? accent : new Color(0x505773));
        g.draw(card);

        int centerY = footerY + (h - footerY) / 2 + 1;
        int buttonLeft = paintPlayButton(g, w - 19, centerY);
        g.setFont(getFont());
        int titleWidth = g.getFontMetrics().stringWidth(title);
        int available = Math.max(1, buttonLeft - 30);
        if (titleWidth > available) g.setFont(getFont().deriveFont(getFont().getSize2D() * available / titleWidth));
        g.setColor(ArcadeLibrary.CREAM);
        FontMetrics metrics = g.getFontMetrics();
        g.drawString(title, 18, centerY + (metrics.getAscent() - metrics.getDescent()) / 2);
        g.dispose();
    }

    private int paintPlayButton(Graphics2D g, int right, int centerY) {
        boolean playing = !isEnabled();
        String label = playing ? "Running" : "Play";
        g.setFont(ArcadeLibrary.LABEL);
        FontMetrics metrics = g.getFontMetrics();
        int width = metrics.stringWidth(label) + (playing ? 25 : 40);
        int left = right - width;
        g.setColor(playing ? new Color(0x424C60) : accent);
        g.fillRoundRect(left, centerY - 16, width, 32, 12, 12);
        g.setColor(playing ? ArcadeLibrary.CREAM : INK);
        if (!playing) {
            g.fillPolygon(new int[]{left + 12, left + 12, left + 20},
                    new int[]{centerY - 5, centerY + 5, centerY}, 3);
        }
        g.drawString(label, left + (playing ? 12 : 26), centerY + (metrics.getAscent() - metrics.getDescent()) / 2);
        return left;
    }
}
