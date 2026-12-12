package games.connectfour;

import java.util.ArrayList;
import java.util.Random;
import java.util.concurrent.CancellationException;

/** A bounded negamax search with alpha–beta pruning. Each score is from the next mover's perspective. */
final class Opponent {
    enum Level { Easy, Medium, Hard }

    private static final int WIN = 100_000;
    private static final int[] ORDER = {3, 2, 4, 1, 5, 0, 6};
    private static final int[] WEIGHTS = {0, 1, 9, 65, 0};
    private static final long[] WINDOWS = windows();

    private Opponent() {}

    /** Easy takes a win if possible and otherwise explores. Medium and Hard anticipate replies. */
    static int choose(Position board, Level level, Random random) {
        if (board.finished()) throw new IllegalStateException("The round is over");
        int best = -1;
        int score = -WIN - 1;
        int choices = 0;
        int depth = level == Level.Hard ? 6 : 3;
        for (int col : ORDER) {
            if (!board.hasRoom(col)) continue;
            Position next = board.drop(col);
            if (next.winningHoles() != 0) return col;
            if (level == Level.Easy) {
                if (random.nextInt(++choices) == 0) best = col;
            } else {
                int value = -search(next, depth - 1, -WIN - 1, -score);
                if (value > score) {
                    score = value;
                    best = col;
                }
            }
        }
        return best;
    }

    private static int search(Position board, int depth, int alpha, int beta) {
        if (Thread.currentThread().isInterrupted()) throw new CancellationException();
        if (board.winningHoles() != 0) return -WIN + board.turns();
        if (board.turns() == Position.COLUMNS * Position.ROWS) return 0;
        if (depth == 0) return estimate(board);
        int best = -WIN - 1;
        for (int col : ORDER) {
            if (!board.hasRoom(col)) continue;
            int value = -search(board.drop(col), depth - 1, -beta, -alpha);
            best = Math.max(best, value);
            alpha = Math.max(alpha, value);
            if (alpha >= beta) break;
        }
        return best;
    }

    /** Values open stretches of two and three, counting both players' chances on equal terms. */
    private static int estimate(Position board) {
        int score = 0;
        for (long window : WINDOWS) {
            int own = Long.bitCount(board.coral() & window);
            int other = Long.bitCount(board.gold() & window);
            if (other == 0) score += WEIGHTS[own];
            if (own == 0) score -= WEIGHTS[other];
        }
        return board.coralTurn() ? score : -score;
    }

    /** Enumerates the 69 horizontal, vertical, and diagonal four-hole windows on a 7×6 rack. */
    private static long[] windows() {
        var windows = new ArrayList<Long>();
        int[][] directions = {{0, 1}, {1, 0}, {1, 1}, {1, -1}};
        for (int col = 0; col < Position.COLUMNS; col++) {
            for (int row = 0; row < Position.ROWS; row++) {
                for (int[] step : directions) {
                    int x = col + 3 * step[0], y = row + 3 * step[1];
                    if (x >= Position.COLUMNS || y < 0 || y >= Position.ROWS) continue;
                    long window = 0;
                    for (int i = 0; i < 4; i++) window |= Position.hole(col + i * step[0], row + i * step[1]);
                    windows.add(window);
                }
            }
        }
        return windows.stream().mapToLong(Long::longValue).toArray();
    }
}
