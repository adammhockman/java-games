package games.towerdefense;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;

/** Rules and continuous, cell-relative motion for one defense of the Heartbloom. */
final class Glasshouse {
    static final int COLS = 13, ROWS = 8, CELLS = ROWS * COLS;
    static final int GATE = 3 * COLS, HEART = 4 * COLS + COLS - 1;
    static final int WAVES = 6, START_DEW = 72, START_HEALTH = 8;
    private static final double MAX_STEP = 1.0 / 45;

    enum Phase { BUILD, WAVE, WON, LOST }

    enum Plant {
        THORN("Thorn spire", "Rapid needles", 20, 2.75, .62, 10, 10),
        FROST("Frost bell", "Slows beetles", 28, 2.60, 1.00, 7, 8),
        SUN("Sun orchid", "Burst damage", 36, 3.05, 1.70, 19, 7);

        final String name, ability;
        final int cost, damage;
        final double range, interval, shotSpeed;

        Plant(String name, String ability, int cost, double range, double interval, int damage, double shotSpeed) {
            this.name = name;
            this.ability = ability;
            this.cost = cost;
            this.range = range;
            this.interval = interval;
            this.damage = damage;
            this.shotSpeed = shotSpeed;
        }
    }

    enum Species { COPPER, SKIMMER, STAG }

    static final class Turret {
        final Plant plant;
        final int cell;
        double cooldown, angle = -Math.PI / 2;
        Turret(Plant plant, int cell) { this.plant = plant; this.cell = cell; }
    }

    static final class Beetle {
        final Species species;
        final int maxHp, bounty;
        final double speed;
        int hp, from = GATE, to = GATE;
        double progress, angle, travel, chill, flash;

        Beetle(Species species, int wave) {
            this.species = species;
            int shell = 13 + wave * 6;
            hp = maxHp = switch (species) { case COPPER -> shell; case SKIMMER -> shell * 3 / 4; case STAG -> shell * 2; };
            bounty = species == Species.STAG ? 6 : 4;
            speed = switch (species) { case COPPER -> 1.04; case SKIMMER -> 1.52; case STAG -> .78; };
        }

        double x() { return cx(from) + (cx(to) - cx(from)) * progress; }
        double y() { return cy(from) + (cy(to) - cy(from)) * progress; }
    }

    static final class Shot {
        final Plant plant;
        final Beetle target;
        double x, y, dx, dy;
        Shot(Turret turret, Beetle target) {
            this.plant = turret.plant;
            this.target = target;
            x = cx(turret.cell);
            y = cy(turret.cell);
        }
    }

    static final class Impact {
        static final double DURATION = .32;
        final double x, y;
        final Plant plant;
        double age;
        Impact(double x, double y, Plant plant) { this.x = x; this.y = y; this.plant = plant; }
    }

    final boolean[] planters = new boolean[CELLS];
    final Turret[] towers = new Turret[CELLS];
    final List<Beetle> beetles = new ArrayList<>();
    final List<Shot> shots = new ArrayList<>();
    final List<Impact> impacts = new ArrayList<>();
    int dew = START_DEW, health = START_HEALTH, wave, waiting;
    boolean paused;
    Phase phase = Phase.BUILD;
    double time, heartPulse;
    private int[] distance;
    private double nextArrival;

    Glasshouse() {
        for (int cell : new int[]{16, 22, 32, 53, 62, 68, 82, 87}) planters[cell] = true;
        distance = distances(-1);
    }

    static double cx(int cell) { return cell % COLS + .5; }
    static double cy(int cell) { return cell / COLS + .5; }

    /** Finds shortest paths from every open tile to the Heartbloom using reverse BFS. */
    private int[] distances(int proposed) {
        int[] field = new int[CELLS];
        Arrays.fill(field, -1);
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        field[HEART] = 0;
        queue.add(HEART);
        while (!queue.isEmpty()) {
            int cell = queue.removeFirst();
            for (int next : NEIGHBORS[cell]) {
                if (next != proposed && towers[next] == null && !planters[next] && field[next] < 0) {
                    field[next] = field[cell] + 1;
                    queue.addLast(next);
                }
            }
        }
        return field;
    }

    private static final int[][] NEIGHBORS = makeNeighbors();

    private static int[][] makeNeighbors() {
        int[][] result = new int[CELLS][];
        for (int cell = 0; cell < CELLS; cell++) {
            int[] adjacent = new int[4];
            int count = 0;
            if (cell % COLS < COLS - 1) adjacent[count++] = cell + 1;
            if (cell / COLS > 0) adjacent[count++] = cell - COLS;
            if (cell / COLS < ROWS - 1) adjacent[count++] = cell + COLS;
            if (cell % COLS > 0) adjacent[count++] = cell - 1;
            result[cell] = Arrays.copyOf(adjacent, count);
        }
        return result;
    }

    int nextCell(int cell) {
        if (distance[cell] > 0) {
            for (int next : NEIGHBORS[cell])
                if (distance[next] == distance[cell] - 1) return next;
        }
        return cell;
    }

    boolean finished() { return phase == Phase.WON || phase == Phase.LOST; }

    /** Returns a player-facing reason for a rejected purchase, or null when the cell is legal. */
    String placementIssue(int cell, Plant plant) {
        if (paused || finished()) return "Construction is closed.";
        if (cell < 0 || cell >= CELLS || cell == GATE || cell == HEART || planters[cell])
            return "Choose an open paving stone.";
        if (towers[cell] != null) return "A plant already grows here.";
        if (dew < plant.cost) return "More dew needed for " + plant.name + ".";
        int[] trial = distances(cell);
        if (trial[GATE] < 0) return "Keep a route open from the gate.";
        for (Beetle beetle : beetles) {
            if (cell == beetle.from || cell == beetle.to || trial[beetle.to] < 0)
                return "Leave a path for the moving beetles.";
        }
        return null;
    }

    String plant(int cell, Plant plant) {
        String issue = placementIssue(cell, plant);
        if (issue != null) return issue;
        towers[cell] = new Turret(plant, cell);
        dew -= plant.cost;
        distance = distances(-1);
        return null;
    }

    /** Selling returns half the cost and immediately reopens that tile to pathfinding. */
    boolean sell(int cell) {
        if (cell < 0 || cell >= CELLS || towers[cell] == null || paused || finished()) return false;
        dew += towers[cell].plant.cost / 2;
        towers[cell] = null;
        distance = distances(-1);
        return true;
    }

    void sendWave() {
        if (phase != Phase.BUILD) return;
        wave++;
        waiting = 3 + wave * 2;
        nextArrival = 0;
        phase = Phase.WAVE;
    }

    void togglePause() {
        if (phase == Phase.WAVE) paused = !paused;
    }

    /** Runs the simulation in small steps so movement and targeting remain stable on slower paints. */
    void advance(double seconds) {
        if (paused) return;
        if (phase != Phase.WAVE) {
            fadeEffects(seconds);
            return;
        }
        while (seconds > 0 && phase == Phase.WAVE) {
            double step = Math.min(seconds, MAX_STEP);
            tick(step);
            seconds -= step;
        }
    }

    private void tick(double dt) {
        time += dt;
        fadeEffects(dt);

        nextArrival -= dt;
        if (waiting > 0 && nextArrival <= 0) {
            int index = 3 + wave * 2 - waiting;
            Species kind = wave >= 3 && index % 5 == 4 ? Species.STAG :
                    wave >= 2 && index % 3 == 1 ? Species.SKIMMER : Species.COPPER;
            beetles.add(new Beetle(kind, wave));
            waiting--;
            nextArrival = Math.max(.58, 1.05 - wave * .055);
        }
        for (Iterator<Beetle> it = beetles.iterator(); it.hasNext();) {
            Beetle beetle = it.next();
            travel(beetle, dt);
            if (beetle.from == HEART) {
                it.remove();
                health--;
                heartPulse = .45;
                if (health == 0) {
                    phase = Phase.LOST;
                    return;
                }
            }
        }
        for (Turret tower : towers) {
            if (tower == null) continue;
            tower.cooldown = Math.max(0, tower.cooldown - dt);
            if (tower.cooldown == 0) fire(tower);
        }
        for (Iterator<Shot> it = shots.iterator(); it.hasNext();) {
            Shot shot = it.next();
            if (advanceShot(shot, dt)) it.remove();
        }
        if (waiting == 0 && beetles.isEmpty()) {
            shots.clear();
            phase = wave == WAVES ? Phase.WON : Phase.BUILD;
            if (phase == Phase.BUILD) dew += 10 + wave * 2;
        }
    }

    /** Lets the last impact finish even when it ended a wave. */
    private void fadeEffects(double dt) {
        heartPulse = Math.max(0, heartPulse - dt);
        for (Impact impact : impacts) impact.age += dt;
        impacts.removeIf(impact -> impact.age >= Impact.DURATION);
    }

    private void travel(Beetle beetle, double dt) {
        double step = beetle.speed * (beetle.chill > 0 ? .5 : 1) * dt;
        beetle.chill = Math.max(0, beetle.chill - dt);
        beetle.flash = Math.max(0, beetle.flash - dt);
        beetle.travel += step;
        while (step > 0 && beetle.from != HEART) {
            if (beetle.from == beetle.to) {
                beetle.to = nextCell(beetle.from);
                beetle.angle = Math.atan2(cy(beetle.to) - cy(beetle.from), cx(beetle.to) - cx(beetle.from));
            }
            double span = Math.min(step, 1 - beetle.progress);
            beetle.progress += span;
            step -= span;
            if (beetle.progress >= 1) {
                beetle.from = beetle.to;
                beetle.progress = 0;
            }
        }
    }

    /** Prioritizes the beetle closest to the exit by remaining path distance. */
    private void fire(Turret turret) {
        Beetle target = null;
        double best = Double.POSITIVE_INFINITY;
        for (Beetle beetle : beetles) {
            double x = beetle.x() - cx(turret.cell), y = beetle.y() - cy(turret.cell);
            if (x * x + y * y > turret.plant.range * turret.plant.range) continue;
            double remaining = distance[beetle.to] + (beetle.from == beetle.to ? 0 : 1 - beetle.progress);
            if (remaining < best) {
                target = beetle;
                best = remaining;
            }
        }
        if (target != null) {
            turret.angle = Math.atan2(target.y() - cy(turret.cell), target.x() - cx(turret.cell));
            shots.add(new Shot(turret, target));
            turret.cooldown = turret.plant.interval;
        }
    }

    private boolean advanceShot(Shot shot, double dt) {
        double x = shot.target.x(), y = shot.target.y();
        double distance = Math.hypot(x - shot.x, y - shot.y);
        double step = shot.plant.shotSpeed * dt;
        if (distance > step) {
            shot.dx = (x - shot.x) / distance;
            shot.dy = (y - shot.y) / distance;
            shot.x += shot.dx * step;
            shot.y += shot.dy * step;
            return false;
        }
        impacts.add(new Impact(x, y, shot.plant));
        for (Iterator<Beetle> it = beetles.iterator(); it.hasNext();) {
            Beetle beetle = it.next();
            if (beetle != shot.target && (shot.plant != Plant.SUN || Math.hypot(beetle.x() - x, beetle.y() - y) > 1.15))
                continue;
            beetle.hp -= shot.plant.damage;
            beetle.flash = .09;
            if (shot.plant == Plant.FROST) beetle.chill = 1.7;
            if (beetle.hp <= 0) {
                dew += beetle.bounty;
                it.remove();
            }
        }
        return true;
    }
}
