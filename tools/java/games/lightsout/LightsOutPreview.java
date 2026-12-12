package games.lightsout;

import javax.imageio.ImageIO;
import javax.swing.AbstractButton;
import javax.swing.JLabel;
import java.awt.Component;
import java.awt.Container;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Random;

/** Exercises the dashboard game's real switches, size controls, winning state, and artwork offscreen. */
public final class LightsOutPreview {
    private static final int SEED = 8142;

    private LightsOutPreview() {}

    public static void run(Path output) throws IOException {
        CircuitChecks.run();
        Random referenceSeed = new Random(SEED);
        LightsOutGame game = new LightsOutGame(new Random(SEED));
        game.setSize(game.getPreferredSize());
        layout(game);
        CircuitBoard board = find(game, CircuitBoard.class, null);
        Circuit reference = new Circuit(4, referenceSeed);
        checkSwitches(board, reference);
        ImageIO.write(paint(game), "png", output.resolve("lights-out.png").toFile());
        checkWireColors(board, reference);
        for (int size = Circuit.MIN_SIZE; size <= Circuit.MAX_SIZE; size++) {
            find(game, AbstractButton.class, size + "×" + size).doClick(0);
            reference = new Circuit(size, referenceSeed);
            layout(game);
            checkSwitches(board, reference);
            int bulb = size - 1;
            AbstractButton button = (AbstractButton) board.getComponent(bulb);
            button.doClick(0);
            reference.press(bulb);
            checkSwitches(board, reference);
            checkWireColors(board, reference);
            if (size == 3) {
                finishSmallCircuit(board, reference);
                find(game, JLabel.class, "Circuit complete!");
                ImageIO.write(paint(game), "png", output.resolve("lights-out-complete.png").toFile());
                find(game, AbstractButton.class, "New circuit").doClick(0);
                layout(game);
                checkSwitches(board, new Circuit(size, referenceSeed));
                find(game, JLabel.class, "0 switches pressed");
            }
        }
        System.out.println("Verified Lights Out switches, wiring, bulb and wire states, grid sizes 3–7, and a completed circuit.");
    }

    /** Enumerates at most 512 switch patterns for this small UI fixture. */
    private static void finishSmallCircuit(CircuitBoard board, Circuit reference) {
        int[] affects = new int[9];
        int dark = 0;
        for (int i = 0; i < affects.length; i++) {
            affects[i] = 1 << i;
            if (!reference.isLit(i)) dark |= 1 << i;
        }
        for (Circuit.Wire wire : reference.wires()) {
            affects[wire.first()] |= 1 << wire.second();
            affects[wire.second()] |= 1 << wire.first();
        }
        for (int pattern = 0; pattern < 1 << affects.length; pattern++) {
            int toggles = 0;
            for (int i = 0; i < affects.length; i++) {
                if ((pattern & (1 << i)) != 0) toggles ^= affects[i];
            }
            if (toggles == dark) {
                for (int i = 0; i < affects.length; i++) {
                    if ((pattern & (1 << i)) != 0) {
                        ((AbstractButton) board.getComponent(i)).doClick(0);
                        reference.press(i);
                    }
                }
                checkSwitches(board, reference);
                checkWireColors(board, reference);
                return;
            }
        }
        throw new IllegalStateException("Unreachable Lights Out fixture");
    }

    private static void checkSwitches(CircuitBoard board, Circuit expected) {
        if (board.getComponentCount() != expected.size() * expected.size())
            throw new IllegalStateException("Missing circuit switches");
        for (int i = 0; i < board.getComponentCount(); i++) {
            AbstractButton button = (AbstractButton) board.getComponent(i);
            if (button.getWidth() < 1 || button.getHeight() < 1
                    || !board.contains(button.getX() + button.getWidth() / 2, button.getY() + button.getHeight() / 2)
                    || button.isEnabled() == expected.isSolved()
                    || !button.getAccessibleContext().getAccessibleName().endsWith(expected.isLit(i) ? ", on" : ", off"))
                throw new IllegalStateException("Incorrect control for bulb " + i);
        }
    }

    /** Samples the exposed middle of each straight wire, away from the glow around its bulbs. */
    private static void checkWireColors(CircuitBoard board, Circuit circuit) {
        BufferedImage image = paint(board);
        for (Circuit.Wire wire : circuit.wires()) {
            if (wire.first() % circuit.size() == wire.second() % circuit.size()) continue;
            Rectangle a = board.getComponent(wire.first()).getBounds();
            Rectangle b = board.getComponent(wire.second()).getBounds();
            double scale = a.getWidth() / 44;
            int x = (int) Math.round((a.getCenterX() + b.getCenterX()) / 2);
            int y = (int) Math.round((a.y + b.y) / 2.0 - 10 * scale);
            boolean glowing = false;
            for (int dy = -2; dy <= 2; dy++) {
                for (int dx = -2; dx <= 2; dx++) {
                    int rgb = image.getRGB(x + dx, y + dy);
                    if (((rgb >>> 16) & 255) > 235 && ((rgb >>> 8) & 255) > 168) glowing = true;
                }
            }
            if (glowing != (circuit.isLit(wire.first()) && circuit.isLit(wire.second())))
                throw new IllegalStateException("Wire glow disagrees with its bulbs: " + wire);
        }
    }

    private static BufferedImage paint(Component component) {
        BufferedImage image = new BufferedImage(component.getWidth(), component.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        component.printAll(g);
        g.dispose();
        return image;
    }

    private static void layout(Container parent) {
        parent.doLayout();
        for (Component child : parent.getComponents())
            if (child instanceof Container container) layout(container);
    }

    private static <T extends Component> T find(Container root, Class<T> type, String text) {
        T match = findChild(root, type, text);
        if (match == null) throw new IllegalStateException("Missing control: " + type.getSimpleName() + " " + text);
        return match;
    }

    private static <T extends Component> T findChild(Container root, Class<T> type, String text) {
        for (Component child : root.getComponents()) {
            if (type.isInstance(child) && (text == null
                    || child instanceof AbstractButton button && text.equals(button.getText())
                    || child instanceof JLabel label && text.equals(label.getText()))) return type.cast(child);
            if (child instanceof Container container) {
                T match = findChild(container, type, text);
                if (match != null) return match;
            }
        }
        return null;
    }
}
