package games.launcher;

import games.boggle.BogglePreview;
import games.connectfour.ConnectFourPreview;
import games.lightsout.LightsOutPreview;
import games.numberslide.NumberSlidePreview;
import games.tetris.TetrisPreview;
import games.towerdefense.TowerDefensePreview;

import javax.imageio.ImageIO;
import javax.swing.JButton;
import javax.swing.JScrollPane;
import javax.swing.SwingUtilities;
import java.awt.Component;
import java.awt.Container;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.Window;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;

/** Headless development entry point. Only the dev source set contains this class. */
public final class DevLauncher {
    private DevLauncher() {}

    public static void main(String[] args) throws Exception {
        if (!GraphicsEnvironment.isHeadless()) {
            throw new IllegalStateException("Offscreen development requires -Djava.awt.headless=true. Use gradlew runDev.");
        }
        String target = args.length == 0 ? "all" : args[0];
        if (args.length > 1) {
            throw new IllegalArgumentException("Choose one target: all, dashboard, or a game ID.");
        }

        Path base = Path.of(System.getProperty("javaGames.previewDir", "build/dev-preview"));
        Path output = Files.createTempDirectory(Files.createDirectories(base), "run-");
        System.out.println("Offscreen previews in " + output.toAbsolutePath());

        List<String> games = new ArrayList<>();
        if (target.equals("all") || target.equals("dashboard")) {
            BufferedImage image = onEventThread(() -> paintDashboard(games));
            ImageIO.write(image, "png", output.resolve("dashboard.png").toFile());
        } else {
            games.add(target);
        }
        if (!target.equals("dashboard")) {
            for (String game : games) {
                switch (game) {
                    case "tetris" -> onEventThread(() -> {
                        TetrisPreview.run(output);
                        return null;
                    });
                    case "number-slide" -> NumberSlidePreview.run(output);
                    case "lights-out" -> onEventThread(() -> {
                        LightsOutPreview.run(output);
                        return null;
                    });
                    case "connect-four" -> onEventThread(() -> {
                        ConnectFourPreview.run(output);
                        return null;
                    });
                    case "tower-defense" -> onEventThread(() -> {
                        TowerDefensePreview.run(output);
                        return null;
                    });
                    case "boggle" -> onEventThread(() -> {
                        BogglePreview.run(output);
                        return null;
                    });
                    default -> throw new IllegalStateException("Missing offscreen exercise for " + game);
                }
            }
        }
        if (Window.getWindows().length != 0) {
            throw new IllegalStateException("The offscreen run created an AWT window.");
        }
        System.out.println("Completed " + target + " with zero AWT windows.");
    }

    private static BufferedImage paintDashboard(List<String> selectedGames) {
        List<JButton> tiles = Launcher.gameTiles((game, tile) -> selectedGames.add(game.id()));
        JScrollPane content = new ArcadeLibrary(tiles).inScrollPane();
        content.setSize(Launcher.librarySize());
        layoutTree(content);
        BufferedImage image = new BufferedImage(content.getWidth(), content.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        try {
            content.printAll(graphics);
        } finally {
            graphics.dispose();
        }
        // Follow the real tiles' action listeners using an in-memory launch callback.
        for (JButton tile : tiles) {
            if (tile.getWidth() == 0 || tile.getHeight() == 0) {
                throw new IllegalStateException("Dashboard tile has no layout: " + tile.getText());
            }
            tile.doClick(0);
        }
        if (selectedGames.size() != tiles.size()) {
            throw new IllegalStateException("Every dashboard tile must select a game.");
        }
        return image;
    }

    private static void layoutTree(Container parent) {
        parent.doLayout();
        for (Component child : parent.getComponents()) {
            if (child instanceof Container container) layoutTree(container);
        }
    }

    private static <T> T onEventThread(Callable<T> action) throws Exception {
        FutureTask<T> task = new FutureTask<>(action);
        SwingUtilities.invokeAndWait(task);
        return task.get();
    }
}
