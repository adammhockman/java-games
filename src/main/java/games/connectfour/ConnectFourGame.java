package games.connectfour;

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
import javax.swing.Timer;
import javax.swing.plaf.metal.MetalButtonUI;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GraphicsEnvironment;
import java.awt.Rectangle;
import java.util.Random;
import java.util.concurrent.Executor;
import java.util.concurrent.FutureTask;
import java.util.function.LongSupplier;

/** Runs a human-versus-computer match on the event thread and searches on a snapshot off thread. */
public final class ConnectFourGame extends JPanel {
    private static final int FRAME_MS = 16;
    private static final long BASE_DROP_NANOS = 150_000_000;
    private static final long NANOS_PER_ROW = 30_000_000;
    private static final Color INK = new Color(0x101321), PAPER = new Color(0xFFF3DB);
    private static final Color MUTED = new Color(0xC5C6D9), PANEL = new Color(0x343952);
    private static final Font LABEL = new Font("Roboto", Font.BOLD, 14);

    private final Random random;
    private final Executor executor;
    private final LongSupplier clock;
    private final Rack rack = new Rack(this::playerDrop);
    private final JLabel status = label("", Rack.CORAL, LABEL.deriveFont(17f));
    private final Timer frames = new Timer(FRAME_MS, event -> advance());
    private Position board = new Position();
    private Opponent.Level level = Opponent.Level.Medium;
    private FutureTask<Integer> thinking;
    private int fallingCol = -1;
    private long dropStart, dropDuration;

    /** Opens the playable window through the dashboard's guarded game entry point. */
    public static void start() {
        WindowedSession.requireInteractive();
        SwingUtilities.invokeLater(() -> {
            JFrame frame = new JFrame("Connect Four");
            ConnectFourGame game = new ConnectFourGame(new Random(), Thread::startVirtualThread, System::nanoTime);
            frame.setIconImage(new ImageIcon(ConnectFourGame.class.getResource("/arcade/java-games.png")).getImage());
            frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
            frame.setContentPane(game);
            frame.pack();
            Rectangle screen = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
            frame.setMinimumSize(new Dimension(Math.min(500, screen.width), Math.min(480, screen.height)));
            frame.setSize(Math.min(screen.width, frame.getWidth()), Math.min(screen.height, frame.getHeight()));
            frame.setLocationRelativeTo(null);
            frame.setVisible(true);
            game.rack.requestFocusInWindow();
        });
    }

    ConnectFourGame(Random random, Executor executor, LongSupplier clock) {
        super(new BorderLayout(0, 12));
        this.random = random;
        this.executor = executor;
        this.clock = clock;
        setBackground(INK);
        setBorder(BorderFactory.createEmptyBorder(18, 22, 17, 22));
        setPreferredSize(new Dimension(744, 707));

        JPanel header = new JPanel(new BorderLayout(10, 5));
        header.setOpaque(false);
        header.add(label("Connect Four", PAPER, new Font("Bricolage Grotesque", Font.BOLD, 32)), BorderLayout.WEST);
        status.setHorizontalAlignment(JLabel.RIGHT);
        header.add(status, BorderLayout.CENTER);
        header.add(label("<html>Connect four in a line. Click a column, or use the arrow keys and Enter.</html>",
                MUTED, LABEL.deriveFont(Font.PLAIN)), BorderLayout.SOUTH);
        add(header, BorderLayout.NORTH);
        add(rack, BorderLayout.CENTER);

        JPanel controls = new JPanel(new BorderLayout(6, 0));
        controls.setOpaque(false);
        JPanel levels = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        levels.setOpaque(false);
        levels.add(label("Opponent  ", MUTED, LABEL));
        ButtonGroup group = new ButtonGroup();
        for (Opponent.Level choice : Opponent.Level.values()) {
            JToggleButton button = new JToggleButton(choice.name());
            style(button);
            button.getAccessibleContext().setAccessibleName(choice + " opponent");
            button.addItemListener(event -> {
                button.setBackground(button.isSelected() ? Rack.GOLD : PANEL);
                button.setForeground(button.isSelected() ? INK : PAPER);
            });
            button.setSelected(choice == level);
            button.addActionListener(event -> {
                if (choice != level) {
                    level = choice;
                    if (thinking != null) startSearch();
                }
                rack.requestFocusInWindow();
            });
            group.add(button);
            levels.add(button);
        }
        controls.add(levels, BorderLayout.WEST);
        JButton reset = new JButton("New round");
        style(reset);
        reset.addActionListener(event -> {
            reset();
            rack.requestFocusInWindow();
        });
        controls.add(reset, BorderLayout.EAST);
        add(controls, BorderLayout.SOUTH);
        updateStatus();
    }

    private static JLabel label(String text, Color color, Font font) {
        JLabel label = new JLabel(text);
        label.setForeground(color);
        label.setFont(font);
        return label;
    }

    private static void style(AbstractButton button) {
        button.setUI(new MetalButtonUI());
        button.setFont(LABEL);
        button.setForeground(PAPER);
        button.setBackground(PANEL);
        button.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(new Color(0x626783)),
                BorderFactory.createEmptyBorder(6, 10, 6, 10)));
    }

    Position position() { return board; }

    private void playerDrop(int col) {
        if (board.coralTurn() && !board.finished() && fallingCol < 0 && board.hasRoom(col)) beginDrop(col);
    }

    private void beginDrop(int col) {
        fallingCol = col;
        dropStart = clock.getAsLong();
        dropDuration = BASE_DROP_NANOS + (Position.ROWS - board.height(col)) * NANOS_PER_ROW;
        rack.showPosition(board, fallingCol, 0);
        updateStatus();
        frames.start();
    }

    /** Polls the private search and animates the chosen disc under gravity using elapsed time. */
    void advance() {
        if (fallingCol >= 0) {
            double progress = (double) (clock.getAsLong() - dropStart) / dropDuration;
            if (progress < 1) {
                rack.showPosition(board, fallingCol, progress);
                return;
            }
            board = board.drop(fallingCol);
            fallingCol = -1;
            rack.showPosition(board, -1, 0);
            updateStatus();
            if (!board.finished() && !board.coralTurn()) startSearch();
            else frames.stop();
        } else if (thinking != null && thinking.isDone()) {
            int col = thinking.resultNow();
            thinking = null;
            beginDrop(col);
        }
    }

    /** A new task replaces any previous opponent decision. Only the event thread can commit its move. */
    private void startSearch() {
        if (thinking != null) thinking.cancel(true);
        Position snapshot = board;
        Opponent.Level strength = level;
        Random choices = new Random(random.nextLong());
        thinking = new FutureTask<>(() -> Opponent.choose(snapshot, strength, choices));
        executor.execute(thinking);
    }

    private void reset() {
        stop();
        board = new Position();
        rack.showPosition(board, -1, 0);
        updateStatus();
    }

    private void updateStatus() {
        if (board.winningHoles() != 0) {
            status.setText(board.coralTurn() ? "Gold wins the round" : "You connected four!");
            status.setForeground(board.coralTurn() ? Rack.GOLD : Rack.CORAL);
        } else if (board.finished()) {
            status.setText("Full rack · Draw");
            status.setForeground(PAPER);
        } else {
            boolean human = board.coralTurn();
            status.setText(human ? (fallingCol < 0 ? "Your turn · Coral" : "Coral drops")
                    : (fallingCol < 0 ? "Gold is thinking…" : "Gold drops"));
            status.setForeground(human ? Rack.CORAL : Rack.GOLD);
        }
    }

    /** Cancels all pending work so a closed window or a fresh rack cannot receive an old reply. */
    void stop() {
        frames.stop();
        if (thinking != null) thinking.cancel(true);
        thinking = null;
        fallingCol = -1;
    }

    @Override public void removeNotify() {
        stop();
        super.removeNotify();
    }
}
