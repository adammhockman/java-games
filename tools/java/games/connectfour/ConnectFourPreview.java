package games.connectfour;

import javax.imageio.ImageIO;
import javax.swing.AbstractButton;
import javax.swing.KeyStroke;
import java.awt.Component;
import java.awt.Container;
import java.awt.Graphics2D;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.Random;
import java.util.concurrent.atomic.AtomicLong;

/** Plays through the actual rack controls, drop animation, and opponent without constructing a window. */
public final class ConnectFourPreview {
    private ConnectFourPreview() {}

    public static void run(Path output) throws IOException {
        checkRules();
        AtomicLong clock = new AtomicLong();
        ArrayDeque<Runnable> searches = new ArrayDeque<>();
        ConnectFourGame game = new ConnectFourGame(new Random(55), searches::add, clock::get);
        try {
            game.setSize(game.getPreferredSize());
            layout(game);
            Rack rack = (Rack) game.getComponent(1);
            findButton(game, "Medium").doClick(0);
            key(rack, KeyEvent.VK_LEFT);
            key(rack, KeyEvent.VK_ENTER);
            key(rack, KeyEvent.VK_ENTER);
            clock.addAndGet(160_000_000);
            game.advance();
            if (game.position().turns() != 0) throw new IllegalStateException("Counter settled before reaching the floor");
            settle(game, clock);
            if (game.position().coral() != Position.hole(2, 0) || searches.size() != 1)
                throw new IllegalStateException("Keyboard drop did not start one computer reply");

            findButton(game, "Hard").doClick(0);
            findButton(game, "New round").doClick(0);
            while (!searches.isEmpty()) searches.remove().run();
            game.advance();
            if (game.position().turns() != 0) throw new IllegalStateException("A stale reply reached a fresh rack");

            for (int col : new int[]{3, 2, 4, 4, 1, 5, 0, 2, 3}) {
                if (game.position().finished()) break;
                int legal = game.position().hasRoom(col) ? col : Opponent.choose(game.position(), Opponent.Level.Easy, new Random(0));
                clickColumn(rack, legal);
                settle(game, clock);
                if (!game.position().finished()) {
                    searches.remove().run();
                    game.advance();
                    settle(game, clock);
                }
                if (game.position().turns() == 6) writeImage(game, output.resolve("connect-four.png"));
            }
            if (game.position().turns() < 7) throw new IllegalStateException("Computer match did not advance");
        } finally {
            game.stop();
        }
        System.out.println("Verified Connect Four lines, draw, opponent tactics, keyboard and mouse drops, and reset during search.");
    }

    private static void checkRules() {
        for (String moves : new String[]{"0616253", "0101020", "0112522363633", "6554144303033"}) {
            Position board = play(moves);
            if (!board.finished() || Long.bitCount(board.winningHoles()) != 4)
                throw new IllegalStateException("Winning line not detected: " + moves);
        }
        Position fullColumn = play("222222");
        if (fullColumn.hasRoom(2) || fullColumn.height(2) != 6 || fullColumn.finished())
            throw new IllegalStateException("Full column changed the outcome");
        Position draw = play("000000111111422222233333344444555556666665");
        if (!draw.finished() || draw.winningHoles() != 0) throw new IllegalStateException("Draw not detected");

        Position win = play("6061524");
        Position block = play("0615060");
        // Gold can take its own horizontal four, or stop coral's vertical threat.
        for (Opponent.Level level : Opponent.Level.values()) {
            if (Opponent.choose(win, level, new Random(0)) != 3) throw new IllegalStateException("Computer missed a win");
        }
        for (Opponent.Level level : new Opponent.Level[]{Opponent.Level.Medium, Opponent.Level.Hard}) {
            if (Opponent.choose(block, level, new Random(1)) != 0) throw new IllegalStateException("Computer missed a block");
        }
    }

    private static Position play(String moves) {
        Position board = new Position();
        for (char move : moves.toCharArray()) board = board.drop(move - '0');
        return board;
    }

    private static void settle(ConnectFourGame game, AtomicLong clock) {
        clock.addAndGet(500_000_000);
        game.advance();
    }

    private static void key(Rack rack, int code) {
        rack.getActionForKeyStroke(KeyStroke.getKeyStroke(code, 0)).actionPerformed(
                new ActionEvent(rack, ActionEvent.ACTION_PERFORMED, "rack key"));
    }

    private static void clickColumn(Rack rack, int column) {
        double scale = Math.min(rack.getWidth() / 690.0, rack.getHeight() / 540.0);
        int x = (int) ((rack.getWidth() - 690 * scale) / 2 + scale * (135 + column * 70));
        rack.dispatchEvent(new MouseEvent(rack, MouseEvent.MOUSE_PRESSED, 1, 0,
                x, rack.getHeight() / 2, 1, false, MouseEvent.BUTTON1));
    }

    private static AbstractButton findButton(Container root, String text) {
        for (Component child : root.getComponents()) {
            if (child instanceof AbstractButton button && text.equals(button.getText())) return button;
            if (child instanceof Container container) {
                AbstractButton found = findButton(container, text);
                if (found != null) return found;
            }
        }
        return null;
    }

    private static void layout(Container root) {
        root.doLayout();
        for (Component child : root.getComponents()) if (child instanceof Container container) layout(container);
    }

    private static void writeImage(Component game, Path path) throws IOException {
        BufferedImage image = new BufferedImage(game.getWidth(), game.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        try {
            game.printAll(g);
        } finally {
            g.dispose();
        }
        ImageIO.write(image, "png", path.toFile());
    }
}
