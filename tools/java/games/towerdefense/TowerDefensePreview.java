package games.towerdefense;

import javax.imageio.ImageIO;
import javax.swing.SwingUtilities;
import java.awt.Component;
import java.awt.Container;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.Point;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;

/** Exercises timed combat, route changes, the actual planting controls, and both campaign outcomes. */
public final class TowerDefensePreview {
    private TowerDefensePreview() {}

    public static void run(Path output) throws IOException {
        if (!GraphicsEnvironment.isHeadless() || !SwingUtilities.isEventDispatchThread())
            throw new IllegalStateException("Use the headless developer launcher on the event thread.");
        checkRoutes();
        checkCampaign();
        TowerDefenseGame game = new TowerDefenseGame();
        game.setSize(game.getPreferredSize());
        layout(game);
        game.seeds[Glasshouse.Plant.SUN.ordinal()].doClick(0);
        clickCell(game, 46);
        check(game.world.towers[46].plant == Glasshouse.Plant.SUN, "plant selector and pointer");
        check(game.world.dew == Glasshouse.START_DEW - 36, "purchase cost");
        game.sell.doClick(0);
        clickCell(game, 46);
        check(game.world.towers[46] == null && game.world.dew == Glasshouse.START_DEW - 18, "uproot refund");
        game.reset.doClick(0);
        check(game.world.health == Glasshouse.START_HEALTH && game.world.dew == Glasshouse.START_DEW, "new game");
        game.send.doClick(0);
        game.advance(3.7);
        check(game.world.beetles.size() == 4, "timed gate arrivals");
        Glasshouse.Beetle leader = game.world.beetles.getFirst();
        double position = leader.x();
        game.pause.doClick(0);
        game.advance(.8);
        check(leader.x() == position && game.world.paused, "pause freezes movement");
        game.pause.doClick(0);
        game.advance(.08);
        check(Math.abs(leader.x() - position) > .02, "beetle moves continuously");
        int occupied = leader.to;
        clickCell(game, occupied);
        check(game.world.towers[occupied] == null && game.world.dew == Glasshouse.START_DEW, "moving beetle keeps its next cell");
        game.seeds[Glasshouse.Plant.FROST.ordinal()].doClick(0);
        clickCell(game, 31);
        game.seeds[Glasshouse.Plant.SUN.ordinal()].doClick(0);
        clickCell(game, 46);
        check(game.world.towers[31] != null && game.world.towers[46] != null, "build during a wave");
        boolean shot = false, impact = false, slow = false, captured = false;
        for (int frame = 0; frame < 1800 && game.world.phase == Glasshouse.Phase.WAVE; frame++) {
            game.advance(1.0 / 60);
            shot |= !game.world.shots.isEmpty();
            impact |= !game.world.impacts.isEmpty();
            slow |= game.world.beetles.stream().anyMatch(beetle -> beetle.chill > 0);
            if (!captured && game.world.beetles.size() >= 3 && !game.world.impacts.isEmpty() && !game.world.shots.isEmpty()) {
                game.map.dispatchEvent(new MouseEvent(game.map, MouseEvent.MOUSE_EXITED, 0, 0, 0, 0, 0, false));
                ImageIO.write(image(game), "png", output.resolve("tower-defense.png").toFile());
                captured = true;
            }
        }
        check(shot && impact && slow && captured, "travelling shots, impact rings, and freeze effects");
        check(game.world.phase == Glasshouse.Phase.BUILD && game.world.health > 0, "second wave unlock");
        game.send.doClick(0);
        check(game.world.wave == 2, "wave control resumes play");
        System.out.println("Verified Tower Defense routing, moving targets, tower effects, economy, pause, and six-wave campaign.");
    }

    /** A wall across all three exits of the gate must be rejected without charging dew. */
    private static void checkRoutes() {
        Glasshouse world = new Glasshouse();
        int openLength = routeLength(world);
        check(world.plant(Glasshouse.GATE, Glasshouse.Plant.THORN) != null, "gate protection");
        check(world.plant(Glasshouse.HEART, Glasshouse.Plant.THORN) != null, "heart protection");
        check(world.plant(Glasshouse.GATE + 1, Glasshouse.Plant.THORN) == null, "place first obstacle");
        check(world.nextCell(Glasshouse.GATE) == Glasshouse.GATE - Glasshouse.COLS && routeLength(world) > openLength,
                "reverse BFS routes around the first obstacle");
        check(world.plant(Glasshouse.GATE - Glasshouse.COLS, Glasshouse.Plant.THORN) == null, "second obstacle");
        int dew = world.dew;
        check(world.plant(Glasshouse.GATE + Glasshouse.COLS, Glasshouse.Plant.THORN) != null
                && world.dew == dew && world.towers[Glasshouse.GATE + Glasshouse.COLS] == null, "atomic blocked purchase");
        check(world.plant(10, Glasshouse.Plant.SUN) != null && world.dew == dew, "affordability check");
        check(world.sell(Glasshouse.GATE + 1) && routeLength(world) == openLength, "short route restored");
    }

    private static int routeLength(Glasshouse world) {
        int cell = Glasshouse.GATE, steps = 0;
        while (cell != Glasshouse.HEART && steps <= Glasshouse.CELLS) {
            cell = world.nextCell(cell);
            check(world.towers[cell] == null && !world.planters[cell], "route stays open");
            steps++;
        }
        check(cell == Glasshouse.HEART, "gate can reach heart");
        return steps;
    }

    /** A legal six-wave defense and an undefended loss exercise both terminal transitions. */
    private static void checkCampaign() {
        Glasshouse defended = new Glasshouse();
        int[] cells = {44, 46, 58, 31, 45, 48, 72, 35, 56, 69, 74, 63};
        Glasshouse.Plant[] order = {Glasshouse.Plant.THORN, Glasshouse.Plant.SUN, Glasshouse.Plant.FROST};
        int placed = 0;
        for (int wave = 1; wave <= Glasshouse.WAVES; wave++) {
            while (placed < cells.length && defended.dew >= order[placed % order.length].cost) {
                check(defended.plant(cells[placed], order[placed % order.length]) == null, "campaign planting");
                placed++;
            }
            defended.sendWave();
            defended.advance(90);
            check(defended.health > 0 && defended.wave == wave, "campaign wave " + wave);
        }
        check(defended.phase == Glasshouse.Phase.WON, "final wave wins");
        defended.sendWave();
        check(defended.wave == Glasshouse.WAVES, "victory is terminal");
        Glasshouse open = new Glasshouse();
        for (int wave = 0; wave < Glasshouse.WAVES && !open.finished(); wave++) {
            open.sendWave();
            open.advance(90);
        }
        check(open.phase == Glasshouse.Phase.LOST && open.health == 0, "undefended heart falls");
    }

    private static void clickCell(TowerDefenseGame game, int cell) {
        Point p = game.map.center(cell);
        game.map.dispatchEvent(new MouseEvent(game.map, MouseEvent.MOUSE_PRESSED, 0, 0, p.x, p.y, 1, false,
                MouseEvent.BUTTON1));
    }

    private static BufferedImage image(Component component) {
        BufferedImage image = new BufferedImage(component.getWidth(), component.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        try { component.printAll(g); } finally { g.dispose(); }
        return image;
    }

    private static void layout(Container parent) {
        parent.doLayout();
        for (Component child : parent.getComponents())
            if (child instanceof Container container) layout(container);
    }

    private static void check(boolean passed, String action) {
        if (!passed) throw new IllegalStateException("Tower Defense check failed for " + action);
    }
}
