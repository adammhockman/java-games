package games.boggle;

import javax.imageio.ImageIO;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JTextField;
import java.awt.Component;
import java.awt.Container;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.event.InputEvent;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.atomic.AtomicLong;

/** Plays a timed match with the real controls, dictionary, rivals, and an offscreen clock. */
public final class BogglePreview {
    private static final int SEED = 3927;

    private BogglePreview() {}

    public static void run(Path output) throws IOException {
        WordBook book = WordBook.load();
        checkRules(book);
        checkRivals(book);
        AtomicLong clock = new AtomicLong(8000);
        BoggleGame game = new BoggleGame(book, new Random(SEED), clock::get);
        game.setSize(game.getPreferredSize());
        layout(game);
        JButton roundButton = find(game, JButton.class, "Start round");
        JTextField entry = find(game, JTextField.class, null);
        JList<?> ledger = find(game, JList.class, null);
        DiceTray tray = find(game, DiceTray.class, null);
        roundButton.doClick(0);
        require(entry.isEnabled(), "Start round did not enable keyboard entry.");

        Random mirror = new Random(SEED);
        BoggleBoard board = BoggleBoard.roll(mirror);
        BoggleRound opponent = new BoggleRound(board, book, BoggleRound.Rival.MEDIUM, mirror);
        opponent.advance(65_000);
        String shared = opponent.rivalWords().iterator().next();
        entry.setText(shared);
        entry.postActionEvent();
        require(ledger.getModel().getSize() == 1, "Typing a word did not add it to the ledger.");
        entry.setText(shared);
        entry.postActionEvent();
        require(ledger.getModel().getSize() == 1, "A duplicate word was scored twice.");

        clock.addAndGet(65_000);
        game.tick();
        List<String> possible = book.candidates(board, 12);
        String dragWord = possible.stream().filter(word -> word.length() >= 4 && !word.equals(shared))
                .findFirst().orElseThrow();
        int[] route = board.pathFor(dragWord);
        mouse(tray, MouseEvent.MOUSE_PRESSED, route[0]);
        for (int i = 1; i < route.length; i++) mouse(tray, MouseEvent.MOUSE_DRAGGED, route[i]);
        require(entry.getText().equals(dragWord), "The traced dice do not spell the expected word.");
        save(game, output.resolve("boggle.png"));
        mouse(tray, MouseEvent.MOUSE_RELEASED, route[route.length - 1]);
        require(ledger.getModel().getSize() == 2, "Releasing a drag did not submit the word.");

        String clickWord = possible.stream().filter(word -> !word.equals(shared) && !word.equals(dragWord))
                .findFirst().orElseThrow();
        for (int cell : board.pathFor(clickWord)) {
            mouse(tray, MouseEvent.MOUSE_PRESSED, cell);
            mouse(tray, MouseEvent.MOUSE_RELEASED, cell);
        }
        find(game, JButton.class, "Enter word").doClick(0);
        require(ledger.getModel().getSize() == 3, "Clicking adjacent dice did not build a word.");

        clock.addAndGet(BoggleRound.DURATION_MS);
        game.tick();
        require(!entry.isEnabled() && roundButton.getText().equals("New round"), "The timer did not close the round.");
        JComboBox<?> category = find(game, JComboBox.class, "Scorecard word group");
        category.setSelectedItem("Shared words");
        require(ledgerContains(ledger, shared), "The scorecard did not list the cancelled word.");
        ledger.setSelectedValue(shared, true);
        save(game, output.resolve("boggle-scorecard.png"));
        checkEarlyFinish(book, game, List.of(shared, dragWord, clickWord));
        roundButton.doClick(0);
        require(entry.isEnabled() && ledger.getModel().getSize() == 0, "A new round inherited previous words.");
        roundButton.doClick(0);
        require(!entry.isEnabled(), "Finish early did not close the match.");
        System.out.println("Verified Boggle dice, dictionary paths, timed rivals, shared scoring, and match controls.");
    }

    /** Submits the same words on a fresh copy, then compares an immediate finish with natural expiry. */
    private static void checkEarlyFinish(WordBook book, BoggleGame natural, List<String> humanWords) {
        BoggleGame early = new BoggleGame(book, new Random(SEED), () -> 8000);
        find(early, JButton.class, "Start round").doClick(0);
        JTextField entry = find(early, JTextField.class, null);
        for (String word : humanWords) {
            entry.setText(word);
            entry.postActionEvent();
        }
        find(early, JButton.class, "Finish early").doClick(0);
        require(!entry.isEnabled() && "0:00 remaining".equals(find(early, JPanel.class, "Round clock")
                .getAccessibleContext().getAccessibleDescription()), "Early finish did not reach the bell.");
        JComboBox<?> naturalCategory = find(natural, JComboBox.class, "Scorecard word group");
        JComboBox<?> earlyCategory = find(early, JComboBox.class, "Scorecard word group");
        for (int i = 0; i < earlyCategory.getItemCount(); i++) {
            naturalCategory.setSelectedIndex(i);
            earlyCategory.setSelectedIndex(i);
            List<?> expected = entries(find(natural, JList.class, null));
            require(expected.equals(entries(find(early, JList.class, null))),
                    "Finishing early changed the rival's discoveries or the shared-word scoring.");
        }
    }

    private static List<?> entries(JList<?> ledger) {
        List<Object> result = new ArrayList<>();
        for (int i = 0; i < ledger.getModel().getSize(); i++) result.add(ledger.getModel().getElementAt(i));
        return result;
    }

    private static void checkRules(WordBook book) {
        BoggleBoard board = new BoggleBoard("QITECARDAREXLONS");
        require(board.pathFor("QUITE").length == 4 && book.contains("QUITE"), "Qu did not supply two letters.");
        require(board.pathFor("QITE").length == 0 && board.pathFor("CAC").length == 0,
                "A bare Q or a reused die was accepted.");
        require(board.pathFor("QUD").length == 0 && board.pathFor("QUA").length == 2,
                "The eight-way adjacency rule failed.");
        BoggleRound round = new BoggleRound(board, book, BoggleRound.Rival.EASY, new Random(91));
        require(round.submit("qu") == BoggleRound.Submission.SHORT, "A two-letter entry was accepted.");
        require(round.submit(" quite ") == BoggleRound.Submission.ACCEPTED, "A valid typed word was rejected.");
        require(round.submit("quite") == BoggleRound.Submission.REPEAT, "Duplicate word was accepted.");
        require(round.submit("ZEBRA") == BoggleRound.Submission.NO_PATH, "A word outside the tray was accepted.");
        require(round.submit("ZZQPQ") == BoggleRound.Submission.UNKNOWN, "An unknown word was accepted.");
        int[] scores = {0, 0, 0, 1, 1, 2, 3, 5, 11, 11};
        for (int length = 0; length < scores.length; length++)
            require(BoggleRound.points("A".repeat(length)) == scores[length], "Incorrect length score.");

        WordBook small = new WordBook();
        small.add("QUITE");
        small.add("QUIT");
        BoggleRound shared = new BoggleRound(board, small, BoggleRound.Rival.EASY, new Random(2));
        shared.submit("QUITE");
        shared.advance(BoggleRound.DURATION_MS);
        require(shared.score(true) == 0 && shared.score(false) == 1, "Shared words must cancel for both sides.");
        require(shared.submit("QUIT") == BoggleRound.Submission.CLOSED, "A word was accepted after time.");
    }

    private static void checkRivals(WordBook book) {
        BoggleBoard board = new BoggleBoard("QITECARDAREXLONS");
        int lastCount = 0;
        for (BoggleRound.Rival level : BoggleRound.Rival.values()) {
            BoggleRound round = new BoggleRound(board, book, level, new Random(SEED));
            round.advance(1);
            require(round.rivalWords().isEmpty(), "The rival submitted words before its first turn.");
            round.advance(BoggleRound.DURATION_MS);
            require(round.rivalWords().size() > lastCount, "Rival strength did not change discovery pace.");
            for (String word : round.rivalWords())
                require(book.contains(word) && board.pathFor(word).length > 0 && word.length() <= level.maxLetters,
                        "Rival found an illegal word.");
            lastCount = round.rivalWords().size();
        }
    }

    private static boolean ledgerContains(JList<?> ledger, String word) {
        for (int i = 0; i < ledger.getModel().getSize(); i++)
            if (ledger.getModel().getElementAt(i).equals(word)) return true;
        return false;
    }

    private static void mouse(DiceTray tray, int id, int cell) {
        Point point = tray.centerOf(cell);
        int button = id == MouseEvent.MOUSE_DRAGGED ? MouseEvent.NOBUTTON : MouseEvent.BUTTON1;
        int modifiers = id == MouseEvent.MOUSE_RELEASED ? 0 : InputEvent.BUTTON1_DOWN_MASK;
        tray.dispatchEvent(new MouseEvent(tray, id, 1, modifiers, point.x, point.y, 1, false, button));
    }

    private static void save(BoggleGame game, Path path) throws IOException {
        layout(game);
        BufferedImage image = new BufferedImage(game.getWidth(), game.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        game.printAll(g);
        g.dispose();
        ImageIO.write(image, "png", path.toFile());
    }

    private static void layout(Container parent) {
        parent.doLayout();
        for (Component child : parent.getComponents())
            if (child instanceof Container container) layout(container);
    }

    private static <T extends Component> T find(Container root, Class<T> type, String name) {
        T result = findChild(root, type, name);
        if (result == null) throw new IllegalStateException("Missing Boggle control " + name);
        return result;
    }

    private static <T extends Component> T findChild(Container root, Class<T> type, String name) {
        for (Component component : root.getComponents()) {
            if (type.isInstance(component) && (name == null
                    || component instanceof JButton button && name.equals(button.getText())
                    || name.equals(component.getAccessibleContext().getAccessibleName()))) return type.cast(component);
            if (component instanceof Container group) {
                T result = findChild(group, type, name);
                if (result != null) return result;
            }
        }
        return null;
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new IllegalStateException(message);
    }
}
