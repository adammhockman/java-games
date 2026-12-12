package games.boggle;

import java.util.Arrays;
import java.util.Random;

/** A four-by-four tray. A Q face always contributes the two letters QU in a single visit. */
final class BoggleBoard {
    static final int SIZE = 4;
    static final int COUNT = SIZE * SIZE;
    private static final String[] DICE = {
            "AAEEGN", "ABBJOO", "ACHOPS", "AFFKPS", "AOOTTW", "CIMOTU", "DEILRX", "DELRVY",
            "DISTTY", "EEGHNW", "EEINSU", "EHRTVW", "EIOSST", "ELRTTY", "HIMNQU", "HLNNRZ"
    };

    private final char[] faces;

    BoggleBoard(String faces) {
        if (faces.length() != COUNT || !faces.matches("[A-Z]+"))
            throw new IllegalArgumentException("A tray needs sixteen capital letters.");
        this.faces = faces.toCharArray();
    }

    /** Rolls every die once and shuffles all sixteen positions. */
    static BoggleBoard roll(Random random) {
        char[] faces = new char[COUNT];
        for (int i = 0; i < COUNT; i++) {
            int destination = random.nextInt(i + 1);
            faces[i] = faces[destination];
            faces[destination] = DICE[i].charAt(random.nextInt(6));
        }
        return new BoggleBoard(new String(faces));
    }

    char face(int cell) { return faces[cell]; }

    String letters(int cell) {
        return faces[cell] == 'Q' ? "QU" : Character.toString(faces[cell]);
    }

    static boolean neighbors(int first, int second) {
        return first != second && Math.abs(first / SIZE - second / SIZE) <= 1
                && Math.abs(first % SIZE - second % SIZE) <= 1;
    }

    /** Finds one legal route for a typed or previously scored word. An empty array means no route. */
    int[] pathFor(String word) {
        if (word.isEmpty()) return new int[0];
        int[] path = new int[COUNT];
        for (int cell = 0; cell < COUNT; cell++) {
            int length = trace(word, cell, 0, 0, 0, path);
            if (length > 0) return Arrays.copyOf(path, length);
        }
        return new int[0];
    }

    private int trace(String word, int cell, int offset, int used, int depth, int[] path) {
        if ((used & (1 << cell)) != 0 || word.charAt(offset) != face(cell)) return 0;
        offset++;
        if (face(cell) == 'Q') {
            if (offset == word.length() || word.charAt(offset) != 'U') return 0;
            offset++;
        }
        path[depth] = cell;
        if (offset == word.length()) return depth + 1;
        used |= 1 << cell;
        for (int next = 0; next < COUNT; next++) {
            if (neighbors(cell, next)) {
                int length = trace(word, next, offset, used, depth + 1, path);
                if (length > 0) return length;
            }
        }
        return 0;
    }
}
