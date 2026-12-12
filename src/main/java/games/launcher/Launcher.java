package games.launcher;

import games.boggle.BoggleGame;
import games.connectfour.ConnectFourGame;
import games.graphics.WindowedSession;
import games.lightsout.LightsOutGame;
import games.numberslide.NumberSlideGame;
import games.tetris.TetrisGame;
import games.towerdefense.TowerDefenseGame;

import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import java.awt.Dimension;
import java.awt.GraphicsEnvironment;
import java.awt.Rectangle;
import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;

public final class Launcher {
    record Game(String id, String title, String cover, Runnable start) {}

    private static final List<Game> GAMES = List.of(
            new Game("tetris", "Tetris", "/arcade/tetris.png", TetrisGame::start),
            new Game("number-slide", "Number Slide", "/arcade/number-slide.png", NumberSlideGame::start),
            new Game("lights-out", "Lights Out", "/arcade/lights-out.png", LightsOutGame::start),
            new Game("connect-four", "Connect Four", "/arcade/connect-four.png", ConnectFourGame::start),
            new Game("tower-defense", "Tower Defense", "/arcade/tower-defense.png", TowerDefenseGame::start),
            new Game("boggle", "Boggle", "/arcade/boggle.png", BoggleGame::start)
    );

    /** Leaves both rows of game covers in reach on a full-size desktop. */
    static Dimension librarySize() {
        return new Dimension(1040, GAMES.size() > 3 ? 850 : 710);
    }

    private final JFrame window = new JFrame("Java Games");
    private final Set<Process> children = ConcurrentHashMap.newKeySet();
    private volatile boolean closing;

    public static void main(String[] args) {
        try {
            WindowedSession.requireInteractive();
        } catch (IllegalStateException blocked) {
            if (System.getProperty("jpackage.app-path") == null) throw blocked;
            // A failing GUI-subsystem launcher can display its own native error dialog.
            System.err.println(blocked.getMessage());
            return;
        }
        if (args.length == 0) {
            SwingUtilities.invokeLater(() -> new Launcher().showLibrary());
            return;
        }
        if (args.length == 2 && args[0].equals("--game")) {
            for (Game game : GAMES) {
                if (game.id().equals(args[1])) {
                    game.start().run();
                    return;
                }
            }
        }
        throw new IllegalArgumentException("Unknown game arguments: " + String.join(" ", args));
    }

    static List<JButton> gameTiles(BiConsumer<Game, JButton> onPlay) {
        List<JButton> tiles = new ArrayList<>();
        for (Game game : GAMES) {
            JButton tile = new GameTile(game.title(), game.cover(), tiles.size());
            tile.addActionListener(event -> onPlay.accept(game, tile));
            tiles.add(tile);
        }
        return tiles;
    }

    private void showLibrary() {
        ArcadeLibrary library = new ArcadeLibrary(gameTiles(this::launch));

        // StdDraw owns its window and can exit its JVM. Each game gets its own process.
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            closing = true;
            children.forEach(Process::destroy);
        }, "close-games"));
        window.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        window.setIconImage(new ImageIcon(Launcher.class.getResource("/arcade/java-games.png")).getImage());
        window.setContentPane(library.inScrollPane());
        Rectangle screen = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        Dimension preferred = librarySize();
        Dimension size = new Dimension(Math.min(preferred.width, screen.width), Math.min(preferred.height, screen.height));
        window.setMinimumSize(new Dimension(Math.min(420, size.width), Math.min(380, size.height)));
        window.setSize(size);
        window.setLocationRelativeTo(null);
        window.setVisible(true);
    }

    private ProcessBuilder gameProcess(Game game) {
        // Run the same native launcher so a desktop game uses its bundled runtime.
        String packagedLauncher = System.getProperty("jpackage.app-path");
        if (packagedLauncher != null) {
            return new ProcessBuilder(packagedLauncher, "--game", game.id());
        }
        String executable = File.separatorChar == '\\' ? "java.exe" : "java";
        Path java = Path.of(System.getProperty("java.home"), "bin", executable);
        return new ProcessBuilder(java.toString(), "-cp", System.getProperty("java.class.path"),
                Launcher.class.getName(), "--game", game.id());
    }

    private void launch(Game game, JButton tile) {
        try {
            Process child = gameProcess(game).inheritIO().start();
            children.add(child);
            if (closing) {
                child.destroy();
                return;
            }
            tile.setEnabled(false);
            tile.setText(game.title() + " (running)");
            child.onExit().thenRun(() -> SwingUtilities.invokeLater(() -> {
                children.remove(child);
                if (closing) {
                    return;
                }
                tile.setText(game.title());
                tile.setEnabled(true);
                if (child.exitValue() != 0) {
                    reportError(game, "The game exited with code " + child.exitValue() + ".");
                }
            }));
        } catch (IOException e) {
            reportError(game, e.getMessage());
        }
    }

    private void reportError(Game game, String message) {
        JOptionPane.showMessageDialog(window, message, game.title(), JOptionPane.ERROR_MESSAGE);
    }
}
