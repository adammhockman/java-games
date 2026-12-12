package games.lightsout;

import games.graphics.WindowedSession;

import javax.swing.AbstractButton;
import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JToggleButton;
import javax.swing.SwingUtilities;
import javax.swing.plaf.metal.MetalButtonUI;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GraphicsEnvironment;
import java.awt.LayoutManager;
import java.awt.Rectangle;
import java.util.Random;

/** The circuit cabinet, its grid selector, and the windowed Lights Out entry point. */
public final class LightsOutGame extends JPanel {
    private static final int START_SIZE = 4;
    private static final Color INK = new Color(0x0E2528);
    private static final Color IVORY = new Color(0xF7EBD1);
    private static final Color MINT = new Color(0xBDDBCF);
    private static final Color GOLD = new Color(0xFFD37C);
    private static final Color CONTROL = new Color(0x315154);
    private static final Font LABEL = new Font("Roboto", Font.BOLD, 14);

    private final Random random;
    private final CircuitBoard board = new CircuitBoard(this::press);
    private final JLabel status = label("", GOLD, LABEL);
    private final JLabel moves = label("", MINT, LABEL.deriveFont(Font.PLAIN));
    private Circuit circuit;
    private int switchesPressed;

    /** Opens a playable circuit in the game process started by the dashboard. */
    public static void start() {
        WindowedSession.requireInteractive();
        SwingUtilities.invokeLater(() -> {
            JFrame frame = new JFrame("Lights Out");
            frame.setIconImage(new ImageIcon(LightsOutGame.class.getResource("/arcade/java-games.png")).getImage());
            frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
            frame.setContentPane(new LightsOutGame(new Random()));
            frame.pack();
            Rectangle screen = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
            frame.setMinimumSize(new Dimension(Math.min(480, screen.width), Math.min(460, screen.height)));
            frame.setSize(Math.min(frame.getWidth(), screen.width), Math.min(frame.getHeight(), screen.height));
            frame.setLocationRelativeTo(null);
            frame.setVisible(true);
        });
    }

    LightsOutGame(Random random) {
        super(new BorderLayout(0, 12));
        this.random = random;
        setPreferredSize(new Dimension(700, 730));
        setBackground(INK);
        setBorder(BorderFactory.createEmptyBorder(18, 20, 15, 20));

        JPanel header = strip(new BorderLayout(0, 3));
        JPanel title = strip(new BorderLayout());
        title.add(label("Lights Out", IVORY, new Font("Bricolage Grotesque", Font.BOLD, 32)), BorderLayout.WEST);
        status.setHorizontalAlignment(JLabel.RIGHT);
        title.add(status, BorderLayout.CENTER);
        header.add(title, BorderLayout.NORTH);
        header.add(label("<html>Light every bulb. Each switch flips its bulb and every bulb wired directly to it.</html>",
                MINT, LABEL.deriveFont(Font.PLAIN)), BorderLayout.CENTER);
        add(header, BorderLayout.NORTH);
        add(board, BorderLayout.CENTER);

        JPanel footer = strip(new BorderLayout(4, 2));
        JPanel sizes = strip(new FlowLayout(FlowLayout.LEFT, 2, 0));
        sizes.add(label("Grid  ", MINT, LABEL));
        ButtonGroup group = new ButtonGroup();
        for (int size = Circuit.MIN_SIZE; size <= Circuit.MAX_SIZE; size++) {
            int gridSize = size;
            JToggleButton button = new JToggleButton(size + "×" + size);
            styleButton(button);
            button.addItemListener(event -> {
                button.setBackground(button.isSelected() ? GOLD : CONTROL);
                button.setForeground(button.isSelected() ? INK : IVORY);
            });
            button.getAccessibleContext().setAccessibleName("New " + size + " by " + size + " circuit");
            button.setSelected(size == START_SIZE);
            button.addActionListener(event -> {
                if (circuit.size() != gridSize) newCircuit(gridSize);
            });
            group.add(button);
            sizes.add(button);
        }
        footer.add(sizes, BorderLayout.WEST);
        JPanel round = strip(new FlowLayout(FlowLayout.RIGHT, 3, 0));
        JButton restart = new JButton("New circuit");
        styleButton(restart);
        restart.setForeground(INK);
        restart.setBackground(GOLD);
        restart.addActionListener(event -> newCircuit(circuit.size()));
        round.add(restart);
        footer.add(round, BorderLayout.EAST);
        header.add(moves, BorderLayout.SOUTH);
        add(footer, BorderLayout.SOUTH);
        newCircuit(START_SIZE);
    }

    private static void styleButton(AbstractButton button) {
        button.setUI(new MetalButtonUI());
        button.setFont(LABEL);
        button.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(0x66867C)), BorderFactory.createEmptyBorder(5, 9, 5, 9)));
        button.setBackground(CONTROL);
        button.setForeground(IVORY);
    }

    private static JPanel strip(LayoutManager layout) {
        JPanel panel = new JPanel(layout);
        panel.setOpaque(false);
        return panel;
    }

    private static JLabel label(String text, Color color, Font font) {
        JLabel label = new JLabel(text);
        label.setForeground(color);
        label.setFont(font);
        return label;
    }

    /** Replaces the wiring and scramble together so every new board is playable. */
    private void newCircuit(int size) {
        circuit = new Circuit(size, random);
        switchesPressed = 0;
        board.setCircuit(circuit);
        updateReadout();
    }

    /** Operates a switch once, then leaves a completed circuit lit for the player to inspect. */
    private void press(int bulb) {
        if (circuit.isSolved()) return;
        circuit.press(bulb);
        switchesPressed++;
        board.updateSwitches();
        updateReadout();
    }

    private void updateReadout() {
        int count = circuit.size() * circuit.size();
        status.setText(circuit.isSolved() ? "Circuit complete!" : circuit.litCount() + " / " + count + " bulbs lit");
        moves.setText(switchesPressed + (switchesPressed == 1 ? " switch pressed" : " switches pressed"));
    }
}
