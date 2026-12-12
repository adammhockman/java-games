package games.lightsout;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/** Verifies random wiring, the physical effect of every switch, and reachability of the all-on goal. */
public final class CircuitChecks {

    private static final int SAMPLES_PER_SIZE = 32;

    private CircuitChecks() {}

    /** Exercises seeded boards at each size offered by the game. */
    public static void run() {

        for (int size = Circuit.MIN_SIZE; size <= Circuit.MAX_SIZE; size++) {
            Set<Set<Circuit.Wire>> layouts = new HashSet<>();
            for (int seed = 0; seed < SAMPLES_PER_SIZE; seed++) {
                ScrambleRandom random = new ScrambleRandom(seed);
                Circuit circuit = new Circuit(size, random);
                Circuit repeat = new Circuit(size, new Random(seed));
                if (!circuit.wires().equals(repeat.wires()) || lights(circuit) != lights(repeat))
                    throw new IllegalStateException("A circuit seed did not reproduce its wiring and lights.");
                layouts.add(Set.copyOf(circuit.wires()));
                boolean[][] linked = checkWiring(size, circuit.wires());
                checkSwitches(circuit, linked);
                for (int bulb = 0; bulb < linked.length; bulb++) {
                    if ((random.lastDraw & (1L << bulb)) != 0)
                        circuit.press(bulb);
                }
                if (!circuit.isSolved() || circuit.litCount() != linked.length)
                    throw new IllegalStateException("Undoing the legal scramble did not light every bulb.");
            }
            if (layouts.size() < 2)
                throw new IllegalStateException("Seeds always produced the same circuit.");
        }
        System.out.println("Verified Lights Out connectivity, switch behavior and solvability at every grid size.");
    }

    /** Builds an independent neighbor table from the wires available to the renderer. */
    private static boolean[][] checkWiring(int size, List<Circuit.Wire> wires) {

        int count = size * size;
        boolean[][] linked = new boolean[count][count];
        int horizontal = 0, vertical = 0, diagonal = 0;
        for (Circuit.Wire wire : wires) {
            int a = wire.first(), b = wire.second();
            if (a < 0 || b >= count || a >= b || linked[a][b])
                throw new IllegalStateException("Invalid or duplicate wire " + wire);
            int rows = b / size - a / size;
            int cols = Math.abs(b % size - a % size);
            if (rows > 1 || cols > 1)
                throw new IllegalStateException("A wire skips past a bulb.");
            if (rows == 0)
                horizontal++;
            else if (cols == 0)
                vertical++;
            else {
                diagonal++;
                int top = (a / size) * size + b % size;
                int bottom = (b / size) * size + a % size;
                if (linked[top][bottom])
                    throw new IllegalStateException("Two diagonal wires cross in the same cell.");
            }
            linked[a][b] = linked[b][a] = true;
        }
        if (horizontal == 0 || vertical == 0 || diagonal == 0 || horizontal + vertical >= 2 * size * (size - 1))
            throw new IllegalStateException("Expected varied wiring with missing grid links.");

        Set<Integer> reached = new HashSet<>();
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        reached.add(0);
        queue.add(0);
        while (!queue.isEmpty()) {
            int bulb = queue.remove();
            for (int neighbor = 0; neighbor < count; neighbor++) {
                if (linked[bulb][neighbor] && reached.add(neighbor))
                    queue.add(neighbor);
            }
        }
        if (reached.size() != count)
            throw new IllegalStateException("The circuit contains a disconnected group of bulbs.");
        return linked;
    }

    /** Presses each switch twice, checking every bulb against its directly visible wiring. */
    private static void checkSwitches(Circuit circuit, boolean[][] linked) {

        long initial = lights(circuit);
        if (circuit.isSolved() || circuit.litCount() <= 1 || circuit.litCount() >= linked.length - 1)
            throw new IllegalStateException("The circuit did not start with a mixture of on and off bulbs.");
        for (int bulb = 0; bulb < linked.length; bulb++) {
            circuit.press(bulb);
            long expected = initial;
            for (int target = 0; target < linked.length; target++) {
                if (bulb == target || linked[bulb][target])
                    expected ^= 1L << target;
            }
            if (lights(circuit) != expected || circuit.litCount() != Long.bitCount(expected))
                throw new IllegalStateException("Switch changed bulbs outside its visible connections.");
            if (circuit.isSolved())
                throw new IllegalStateException("A single press solved the opening board.");
            circuit.press(bulb);
            if (lights(circuit) != initial)
                throw new IllegalStateException("Pressing a switch twice changed the board.");
        }
    }

    /** Captures the publicly visible state of the bulbs for comparison. */
    private static long lights(Circuit circuit) {
        long lit = 0;
        for (int bulb = 0; bulb < circuit.size() * circuit.size(); bulb++) {
            if (circuit.isLit(bulb))
                lit |= 1L << bulb;
        }
        return lit;
    }

    /** Saves the final scramble's press selection to replay it without implementing a solver. */
    private static final class ScrambleRandom extends Random {
        private long lastDraw;

        private ScrambleRandom(long seed) {
            super(seed);
        }

        @Override
        public long nextLong() {
            lastDraw = super.nextLong();
            return lastDraw;
        }
    }
}
