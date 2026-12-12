package games.boggle;

import games.graphics.WindowedSession;

import javax.swing.BorderFactory;
import javax.swing.DefaultListCellRenderer;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.GridLayout;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.KeyEvent;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.function.LongSupplier;

/** A three-minute word match played at a letterpress dice table. */
public final class BoggleGame extends JPanel {
    private static final Color TABLE = new Color(0x163F3D);
    private static final Color INK = new Color(0x163E3C);
    private static final Color PAPER = new Color(0xF5E9D0);
    private static final Color MUTED = new Color(0xBDD3BF);
    private static final Color GOLD = new Color(0xF0C785);
    private static final Font DISPLAY = new Font("Georgia", Font.BOLD, 39);
    private static final Font LABEL = new Font("Dialog", Font.BOLD, 14);
    private static final int PULSE_MS = 150;
    private static final String YOURS = "Your words";
    private static final String THEIRS = "Rival words";
    private static final String SHARED = "Shared words";

    private final WordBook book;
    private final Random random;
    private final LongSupplier clock;
    private final DiceTray tray;
    private final ClockFace dial = new ClockFace();
    private final JTextField entry = new JTextField(12);
    private final JButton submit = button("Enter word");
    private final JButton roundButton = button("Start round");
    private final JComboBox<BoggleRound.Rival> difficulty = new JComboBox<>(BoggleRound.Rival.values());
    private final JComboBox<String> category = new JComboBox<>(new String[]{YOURS, THEIRS, SHARED});
    private final JList<String> words = new JList<>();
    private final JLabel message = label("Choose a rival and start the round.", MUTED, LABEL.deriveFont(Font.PLAIN));
    private final JLabel stats = label(" ", INK, LABEL);
    private final JLabel ledgerTitle = label("Word ledger", INK, DISPLAY.deriveFont(23f));
    private final Timer timer;
    private BoggleRound round;
    private long started;
    private boolean enteringTrace;

    /** Opens the interactive table from the game launcher. */
    public static void start() {
        WindowedSession.requireInteractive();
        WordBook book;
        try {
            book = WordBook.load();
        } catch (IOException ex) {
            throw new UncheckedIOException("Could not load the Boggle dictionary.", ex);
        }
        SwingUtilities.invokeLater(() -> {
            JFrame frame = new JFrame("Boggle");
            frame.setIconImage(new ImageIcon(BoggleGame.class.getResource("/arcade/java-games.png")).getImage());
            frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
            frame.setContentPane(new BoggleGame(book, new Random(), () -> System.nanoTime() / 1_000_000L));
            frame.pack();
            Rectangle screen = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
            frame.setMinimumSize(new Dimension(Math.min(650, screen.width), Math.min(525, screen.height)));
            frame.setSize(Math.min(frame.getWidth(), screen.width), Math.min(frame.getHeight(), screen.height));
            frame.setLocationRelativeTo(null);
            frame.setVisible(true);
        });
    }

    BoggleGame(WordBook book, Random random, LongSupplier clock) {
        super(new BorderLayout(0, 12));
        this.book = book;
        this.random = random;
        this.clock = clock;
        setBackground(TABLE);
        setPreferredSize(new Dimension(820, 668));
        setBorder(BorderFactory.createEmptyBorder(13, 20, 16, 20));
        timer = new Timer(PULSE_MS, event -> tick());

        JPanel header = panel(new BorderLayout(10, 2));
        JPanel heading = panel(new BorderLayout());
        heading.add(label("Boggle", PAPER, DISPLAY), BorderLayout.NORTH);
        heading.add(label("<html>Find words of 3+ letters by joining neighboring dice in any direction.</html>",
                MUTED, LABEL.deriveFont(Font.PLAIN)), BorderLayout.SOUTH);
        header.add(heading, BorderLayout.CENTER);
        header.add(dial, BorderLayout.EAST);
        add(header, BorderLayout.NORTH);

        tray = new DiceTray(new DiceTray.Input() {
            @Override public void traceChanged(String word) {
                setEntry(word);
                message.setText("Release to enter a drag, or press Enter after clicking dice.");
                entry.requestFocusInWindow();
            }
            @Override public void submitTrace() { submitWord(); }
        });
        JPanel middle = panel(new BorderLayout(16, 0));
        middle.add(tray, BorderLayout.CENTER);
        middle.add(makeLedger(), BorderLayout.EAST);
        add(middle, BorderLayout.CENTER);
        add(makeControls(), BorderLayout.SOUTH);

        entry.getDocument().addDocumentListener(new DocumentListener() {
            private void edited() { if (!enteringTrace) tray.clearPath(); }
            @Override public void insertUpdate(DocumentEvent e) { edited(); }
            @Override public void removeUpdate(DocumentEvent e) { edited(); }
            @Override public void changedUpdate(DocumentEvent e) { edited(); }
        });
        entry.addActionListener(event -> submitWord());
        registerKeyboardAction(event -> { setEntry(""); tray.clearPath(); },
                KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), JComponent.WHEN_IN_FOCUSED_WINDOW);
        submit.addActionListener(event -> submitWord());
        roundButton.addActionListener(event -> {
            if (playing()) advanceRound(BoggleRound.DURATION_MS);
            else startRound();
        });
        difficulty.setSelectedItem(BoggleRound.Rival.MEDIUM);
        category.addActionListener(event -> {
            if (round != null && round.finished()) {
                tray.clearPath();
                updateLedger();
            }
        });
        words.addListSelectionListener(event -> {
            String selected = words.getSelectedValue();
            if (!event.getValueIsAdjusting() && selected != null && round != null && round.finished())
                tray.showPath(round.board.pathFor(selected));
        });
        setRoundControls(false);
        stats.setText("Shared words score zero.");
    }

    private JPanel makeLedger() {
        JPanel ledger = new JPanel(new BorderLayout(0, 10));
        ledger.setPreferredSize(new Dimension(226, 300));
        ledger.setBackground(PAPER);
        ledger.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(new Color(0xBEA27D), 2),
                BorderFactory.createEmptyBorder(14, 14, 12, 14)));
        JPanel top = panel(new GridLayout(0, 1, 0, 3));
        top.add(ledgerTitle);
        top.add(stats);
        ledger.add(top, BorderLayout.NORTH);

        words.setFont(new Font("Georgia", Font.PLAIN, 18));
        words.setBackground(PAPER);
        words.setForeground(INK);
        words.setSelectionBackground(new Color(0xC5D8C4));
        words.setSelectionForeground(INK);
        words.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        words.setFixedCellHeight(29);
        words.getAccessibleContext().setAccessibleName("Word ledger");
        words.setCellRenderer(new DefaultListCellRenderer() {
            @Override public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                                   boolean selected, boolean focus) {
                super.getListCellRendererComponent(list, value, index, selected, focus);
                String word = value.toString();
                int points = SHARED.equals(category.getSelectedItem()) ? 0 : BoggleRound.points(word);
                setText(word + "   ·   " + points);
                setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, new Color(0xDECFB1)));
                return this;
            }
        });
        JScrollPane scroll = new JScrollPane(words);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getViewport().setBackground(PAPER);
        ledger.add(scroll, BorderLayout.CENTER);
        category.setFont(LABEL);
        category.getAccessibleContext().setAccessibleName("Scorecard word group");
        ledger.add(category, BorderLayout.SOUTH);
        return ledger;
    }

    private JPanel makeControls() {
        JPanel controls = panel(new BorderLayout(0, 8));
        JPanel input = panel(new BorderLayout(8, 0));
        JLabel word = label("Word", PAPER, LABEL);
        word.setLabelFor(entry);
        input.add(word, BorderLayout.WEST);
        entry.setFont(new Font("Georgia", Font.BOLD, 18));
        entry.setBackground(PAPER);
        entry.setForeground(INK);
        entry.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(new Color(0xA98D69)),
                BorderFactory.createEmptyBorder(5, 10, 5, 10)));
        input.add(entry, BorderLayout.CENTER);
        input.add(submit, BorderLayout.EAST);
        controls.add(input, BorderLayout.NORTH);
        controls.add(message, BorderLayout.CENTER);
        JPanel footer = panel(new BorderLayout(5, 0));
        JPanel options = panel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        JLabel rival = label("Rival   ", PAPER, LABEL);
        rival.setLabelFor(difficulty);
        difficulty.setFont(LABEL);
        options.add(rival);
        options.add(difficulty);
        footer.add(options, BorderLayout.WEST);
        footer.add(roundButton, BorderLayout.EAST);
        controls.add(footer, BorderLayout.SOUTH);
        return controls;
    }

    private static JPanel panel(java.awt.LayoutManager layout) {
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

    private static JButton button(String title) {
        JButton button = new JButton(title);
        button.setFont(LABEL);
        button.setForeground(INK);
        button.setBackground(GOLD);
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return button;
    }

    private boolean playing() { return round != null && !round.finished(); }

    private void startRound() {
        BoggleBoard board = BoggleBoard.roll(random);
        round = new BoggleRound(board, book, (BoggleRound.Rival) difficulty.getSelectedItem(), random);
        started = clock.getAsLong();
        category.setSelectedIndex(0);
        setEntry("");
        tray.showBoard(board, true);
        dial.setRemaining(BoggleRound.DURATION_MS);
        roundButton.setText("Finish early");
        roundButton.setToolTipText("End your turn and fast-forward the rival to the final bell.");
        ledgerTitle.setText("Word ledger");
        setRoundControls(true);
        message.setText("Type and press Enter, or drag across dice and release. Esc clears a trace.");
        updateLedger();
        if (isShowing()) timer.start();
        entry.requestFocusInWindow();
    }

    private void setRoundControls(boolean playing) {
        difficulty.setEnabled(!playing);
        entry.setEnabled(playing);
        submit.setEnabled(playing);
        category.setVisible(round != null && round.finished());
    }

    private void setEntry(String word) {
        enteringTrace = true;
        try { entry.setText(word); }
        finally { enteringTrace = false; }
    }

    /** Advances against a monotonic clock so gameplay remains fair when frames are delayed. */
    void tick() {
        if (playing()) advanceRound(clock.getAsLong() - started);
    }

    /** An early finish and a natural timeout use the same rival schedule and final clock reading. */
    private void advanceRound(long elapsed) {
        int previous = round.rivalWords().size();
        round.advance(elapsed);
        dial.setRemaining(round.remainingMs());
        if (round.finished()) showResults();
        else if (previous != round.rivalWords().size()) updateStats();
    }

    private void submitWord() {
        tick();
        if (!playing()) return;
        String word = entry.getText().strip().toUpperCase(Locale.ROOT);
        BoggleRound.Submission result = round.submit(word);
        message.setText(switch (result) {
            case ACCEPTED -> word + " entered. Shared words cancel at the bell.";
            case SHORT -> "Use at least three letters. A Qu die supplies both Q and U.";
            case UNKNOWN -> "That word is outside this game's dictionary.";
            case NO_PATH -> "Join neighboring dice without using a die twice.";
            case REPEAT -> word + " is already in your ledger.";
            case CLOSED -> "The round has ended.";
        });
        if (result == BoggleRound.Submission.ACCEPTED) {
            setEntry("");
            tray.clearPath();
            updateLedger();
        } else {
            tray.clearPath();
            entry.selectAll();
        }
        entry.requestFocusInWindow();
    }

    private void showResults() {
        timer.stop();
        tray.showBoard(round.board, false);
        setEntry("");
        setRoundControls(false);
        roundButton.setText("New round");
        roundButton.setToolTipText(null);
        int human = round.score(true), rival = round.score(false);
        ledgerTitle.setText(human == rival ? "Draw" : human > rival ? "You win" : "Rival wins");
        message.setText("Select a scorecard word to follow its path. Shared words earn neither side points.");
        updateLedger();
    }

    private void updateStats() {
        if (round.finished()) stats.setText("You " + round.score(true) + "  ·  Rival " + round.score(false) + " pts");
        else stats.setText("Words   " + round.humanWords().size() + " you   /   " + round.rivalWords().size() + " rival");
    }

    private void updateLedger() {
        List<String> entries = new ArrayList<>();
        if (!round.finished()) {
            entries.addAll(round.humanWords());
            Collections.reverse(entries);
        } else {
            String group = (String) category.getSelectedItem();
            if (THEIRS.equals(group)) {
                entries.addAll(round.rivalWords());
                entries.removeAll(round.humanWords());
            } else {
                entries.addAll(round.humanWords());
                if (SHARED.equals(group)) entries.retainAll(round.rivalWords());
                else entries.removeAll(round.rivalWords());
            }
            Collections.sort(entries);
        }
        words.setListData(entries.toArray(String[]::new));
        updateStats();
    }

    @Override public void addNotify() {
        super.addNotify();
        if (playing()) timer.start();
    }

    @Override public void removeNotify() {
        timer.stop();
        super.removeNotify();
    }

    /** Brass instrument with a ticking hand and a digital readout of the remaining round time. */
    private static final class ClockFace extends JPanel {
        private int seconds = (int) (BoggleRound.DURATION_MS / 1000);

        ClockFace() {
            setOpaque(false);
            setPreferredSize(new Dimension(162, 65));
            getAccessibleContext().setAccessibleName("Round clock");
            getAccessibleContext().setAccessibleDescription("3:00 remaining");
        }

        void setRemaining(long millis) {
            int next = (int) ((millis + 999) / 1000);
            if (next != seconds) {
                seconds = next;
                getAccessibleContext().setAccessibleDescription(time() + " remaining");
                repaint();
            }
        }

        private String time() { return String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60); }

        @Override protected void paintComponent(Graphics source) {
            Graphics2D g = (Graphics2D) source.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int cy = getHeight() / 2, cx = 32;
            g.setPaint(new GradientPaint(4, cy - 26, GOLD, 53, cy + 24, new Color(0x9E7851)));
            g.fillOval(cx - 27, cy - 27, 54, 54);
            g.setColor(new Color(0xF3E7CB));
            g.fillOval(cx - 22, cy - 22, 44, 44);
            for (int i = 0; i < 12; i++) {
                double angle = Math.PI * i / 6;
                g.setColor(INK);
                g.drawLine(cx + (int) (18 * Math.sin(angle)), cy - (int) (18 * Math.cos(angle)),
                        cx + (int) (21 * Math.sin(angle)), cy - (int) (21 * Math.cos(angle)));
            }
            double hand = seconds * Math.PI / 30;
            g.setStroke(new BasicStroke(2.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.setColor(new Color(0x9B5139));
            g.drawLine(cx, cy, cx + (int) (16 * Math.sin(hand)), cy - (int) (16 * Math.cos(hand)));
            g.setColor(INK);
            g.fillOval(cx - 3, cy - 3, 6, 6);
            g.setFont(LABEL.deriveFont(Font.PLAIN, 12f));
            g.setColor(MUTED);
            g.drawString("Time left", 68, cy - 7);
            g.setFont(DISPLAY.deriveFont(28f));
            g.setColor(seconds <= 15 ? GOLD : PAPER);
            g.drawString(time(), 67, cy + 20);
            g.dispose();
        }
    }
}
