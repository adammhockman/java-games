package games.lightsout;

import edu.princeton.cs.algs4.UF;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Random;
import java.util.Set;

/** A connected board of bulbs. Each switch toggles its own bulb and the bulbs wired directly to it. */
public final class Circuit {

    public static final int MIN_SIZE = 3;
    public static final int MAX_SIZE = 7;

    /** One undirected connection, with both bulb indices in row-major order. */
    public record Wire(int first, int second) {}

    private final int size;
    private final List<Wire> wires;
    private final long[] switches;
    private final long allBulbs;
    private long lit;

    /**
     * Generates the wiring, then scrambles an all-on board with legal switch presses.
     * The same size and random seed reproduce both the wiring and the opening lights.
     *
     * @param size number of rows and columns, from 3 through 7
     * @param random source used to choose wires and switches
     */
    public Circuit(int size, Random random) {

        if (size < MIN_SIZE || size > MAX_SIZE)
            throw new IllegalArgumentException("Circuit size must be between " + MIN_SIZE + " and " + MAX_SIZE);
        this.size = size;
        wires = makeWires(size, random);
        switches = new long[size * size];
        allBulbs = (1L << switches.length) - 1;

        for (int bulb = 0; bulb < switches.length; bulb++)
            switches[bulb] = 1L << bulb;
        for (Wire wire : wires) {
            switches[wire.first] |= 1L << wire.second;
            switches[wire.second] |= 1L << wire.first;
        }
        scramble(random);
    }

    /** Returns the number of bulbs on one side. */
    public int size() {
        return size;
    }

    /** Returns each physical wire once, including wires whose bulbs are currently dark. */
    public List<Wire> wires() {
        return wires;
    }

    /** Returns whether the bulb at this row-major index is lit. */
    public boolean isLit(int bulb) {
        Objects.checkIndex(bulb, switches.length);
        return (lit & (1L << bulb)) != 0;
    }

    /** Returns the total number of bulbs that are currently on. */
    public int litCount() {
        return Long.bitCount(lit);
    }

    /** Toggles the specified bulb and each bulb at the other end of one of its wires. */
    public void press(int bulb) {
        lit ^= switches[bulb];
    }

    /** Returns whether all bulbs, and hence every connection in the circuit, are lit. */
    public boolean isSolved() {
        return lit == allBulbs;
    }

    /**
     * Builds a randomized spanning tree with horizontal, vertical, and diagonal wires.
     * Each unit square offers only one diagonal, so rendered wires cannot cross.
     * A few additional connections make loops without filling in every grid edge.
     */
    private static List<Wire> makeWires(int size, Random random) {

        List<Wire> candidates = new ArrayList<>();
        for (int row = 0; row < size; row++) {
            for (int col = 0; col < size; col++) {
                int bulb = row * size + col;
                if (col + 1 < size)
                    candidates.add(new Wire(bulb, bulb + 1));
                if (row + 1 < size)
                    candidates.add(new Wire(bulb, bulb + size));
                if (row + 1 < size && col + 1 < size)
                    candidates.add(random.nextBoolean() ? new Wire(bulb, bulb + size + 1)
                            : new Wire(bulb + 1, bulb + size));
            }
        }
        Collections.shuffle(candidates, random);

        UF components = new UF(size * size);
        Set<Wire> selected = new LinkedHashSet<>();
        boolean[] directions = new boolean[3];
        for (Wire wire : candidates) {
            int delta = wire.second - wire.first;
            int direction = delta == 1 ? 0 : delta == size ? 1 : 2;
            if (!directions[direction] && connect(wire, components, selected))
                directions[direction] = true;
        }
        for (Wire wire : candidates)
            connect(wire, components, selected);

        candidates.removeAll(selected);
        Collections.shuffle(candidates, random);
        selected.addAll(candidates.subList(0, size * size / 5));
        return List.copyOf(selected);
    }

    /** Joins two separate components and keeps the wire that connected them. */
    private static boolean connect(Wire wire, UF components, Set<Wire> selected) {

        if (components.find(wire.first) == components.find(wire.second))
            return false;
        components.union(wire.first, wire.second);
        selected.add(wire);
        return true;
    }

    /** Selects a mixture of lit and dark bulbs that requires at least two presses to solve. */
    private void scramble(Random random) {

        int minPerState = Math.max(2, switches.length / 4);
        long dark;
        do {
            lit = allBulbs;
            long presses = random.nextLong();
            for (int bulb = 0; bulb < switches.length; bulb++) {
                if ((presses & (1L << bulb)) != 0)
                    press(bulb);
            }
            dark = allBulbs ^ lit;
        } while (litCount() < minPerState || Long.bitCount(dark) < minPerState || isSinglePress(dark));
    }

    /** A single press can finish the puzzle exactly when it toggles all and only the dark bulbs. */
    private boolean isSinglePress(long dark) {
        return Arrays.stream(switches).anyMatch(mask -> mask == dark);
    }
}
