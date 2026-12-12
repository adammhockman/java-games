package games.tetris;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Searches legal inputs for the falling piece and the single piece shown in the preview. */
final class TetrisAutoPlayer {

    private static final int LINE_REWARD = 48;
    private static final int HOLE_PENALTY = 70;
    private static final int HEIGHT_PENALTY = 5;
    private static final int PEAK_PENALTY = 4;
    private static final int ROUGHNESS_PENALTY = 6;

    /** Inputs are tried in this order so equally short routes move and rotate before descending. */
    private static final Move[] INPUTS = { Move.LEFT, Move.RIGHT, Move.ROTATE, Move.DOWN };

    enum Move {
        LEFT('L'), RIGHT('R'), ROTATE('F'), DOWN('D'), DROP(' ');

        private final char key;

        Move(char key) {
            this.key = key;
        }
    }

    /** The event thread owns the live board and gives the planner detached copies of these fields. */
    record Snapshot(boolean[][] settled, TetrisPiece active, TetrisPiece preview) { }

    private TetrisAutoPlayer() { }

    /**
     * Selects the highest-rated two-piece outcome reachable by legal inputs. The returned
     * route moves only the current piece and ends with the same hard drop available to the player.
     * Ties favor the better immediate board, then the shorter route. A blocked preview spawn
     * loses to every surviving choice. Interrupting the search returns an empty route.
     */
    static List<Move> plan(Snapshot board) {

        Geometry falling = new Geometry(board.active());
        Geometry preview = new Geometry(board.preview());
        List<Move> bestRoute = List.of();
        double bestPair = Double.NEGATIVE_INFINITY;
        int bestImmediate = Integer.MIN_VALUE;

        for (Landing first : falling.landings(board.settled(), falling.origin, true)) {
            if (Thread.currentThread().isInterrupted())
                return List.of();
            boolean[][] cells = TetrisBoard.copyGrid(board.settled());
            int lines = TetrisBoard.lockPiece(cells, null, first.piece());
            int immediate = LINE_REWARD * lines + rateSurface(cells);
            double pair = ratePreview(preview, cells) + LINE_REWARD * lines;

            if (pair > bestPair || (pair == bestPair && immediate > bestImmediate)
                    || (pair == bestPair && immediate == bestImmediate && first.route().size() < bestRoute.size())) {
                bestRoute = first.route();
                bestPair = pair;
                bestImmediate = immediate;
            }
        }
        return Thread.currentThread().isInterrupted() ? List.of() : bestRoute;
    }

    /** Rates the best legal reply for the preview, including gravity's first step on spawning. */
    private static double ratePreview(Geometry preview, boolean[][] cells) {

        Pose spawn = preview.origin;
        if (TetrisBoard.collisions(cells, spawn.piece))
            return Double.NEGATIVE_INFINITY;

        Pose firstFall = spawn.next[Move.DOWN.ordinal()];
        if (firstFall == null || TetrisBoard.collisions(cells, firstFall.piece))
            return rateLanding(cells, spawn.piece); // Gravity locks it before the next input.

        double best = Double.NEGATIVE_INFINITY;
        for (Landing second : preview.landings(cells, firstFall, false))
            best = Math.max(best, rateLanding(cells, second.piece()));
        return best;
    }

    /** Applies a possible landing to a trial board and rates its lines and resulting surface. */
    private static int rateLanding(boolean[][] cells, TetrisPiece piece) {

        boolean[][] trial = TetrisBoard.copyGrid(cells);
        int lines = TetrisBoard.lockPiece(trial, null, piece);
        return LINE_REWARD * lines + rateSurface(trial);
    }

    /** Penalizes covered empty cells, high stacks, and large height differences between neighbors. */
    private static int rateSurface(boolean[][] cells) {

        int holes = 0;
        int totalHeight = 0;
        int peak = 0;
        int roughness = 0;
        int previousHeight = 0;
        for (int col = 0; col < cells[0].length; col++) {
            int height = 0;
            for (int row = 0; row < cells.length; row++) {
                if (cells[row][col] && height == 0)
                    height = cells.length - row;
                else if (!cells[row][col] && height > 0)
                    holes++;
            }
            totalHeight += height;
            peak = Math.max(peak, height);
            if (col > 0)
                roughness += Math.abs(previousHeight - height);
            previousHeight = height;
        }
        return -HOLE_PENALTY * holes - HEIGHT_PENALTY * totalHeight
                - PEAK_PENALTY * peak - ROUGHNESS_PENALTY * roughness;
    }

    /** A pivot and four board entries identify a position under the game's original rotation rules. */
    private record Position(int pivot, int a, int b, int c, int d) {
        static Position of(TetrisPiece piece) {
            int[] cells = piece.getCoordinates();
            return new Position(piece.getPivot(), cells[0], cells[1], cells[2], cells[3]);
        }
    }

    /** A piece position and its possible single inputs on an empty board. */
    private static final class Pose {
        final TetrisPiece piece;
        final int index;
        final Pose[] next = new Pose[INPUTS.length];

        Pose(TetrisPiece piece, int index) {
            this.piece = piece;
            this.index = index;
        }
    }

    /** A possible final position, with its input sequence when planning the active piece. */
    private record Landing(TetrisPiece piece, List<Move> route) { }

    /**
     * Builds the movement graph using the same boundary and rotation checks as keyboard input.
     * The preview reuses this graph on every trial board; only the occupied cells change.
     */
    private static final class Geometry {
        final ArrayList<Pose> poses = new ArrayList<>();
        final Pose origin;

        Geometry(TetrisPiece piece) {
            origin = new Pose(piece, 0);
            poses.add(origin);
            Map<Position, Pose> known = new HashMap<>();
            known.put(Position.of(piece), origin);
            for (int index = 0; index < poses.size(); index++) {
                if (Thread.currentThread().isInterrupted())
                    return;
                Pose from = poses.get(index);
                for (Move move : INPUTS) {
                    TetrisPiece moved = TetrisBoard.movedPiece(from.piece, move.key);
                    if (moved == null)
                        continue;
                    Position position = Position.of(moved);
                    Pose to = known.get(position);
                    if (to == null) {
                        to = new Pose(moved, poses.size());
                        poses.add(to);
                        known.put(position, to);
                    }
                    from.next[move.ordinal()] = to;
                }
            }
        }

        /**
         * Searches collision-free positions breadth first. At each position, consider hard drop
         * as the final input. The first route to each landing takes the fewest such inputs.
         * Soft drops also allow lateral moves and rotations below ledges.
         */
        List<Landing> landings(boolean[][] cells, Pose start, boolean keepRoutes) {

            boolean[] open = new boolean[poses.size()];
            for (Pose pose : poses)
                open[pose.index] = !TetrisBoard.collisions(cells, pose.piece);
            if (!open[start.index])
                return List.of();

            boolean[] seenLanding = new boolean[poses.size()];
            Pose[] previous = new Pose[poses.size()];
            Move[] input = new Move[poses.size()];
            ArrayList<Landing> choices = new ArrayList<>();
            ArrayDeque<Pose> queue = new ArrayDeque<>();
            previous[start.index] = start;
            queue.add(start);

            while (!queue.isEmpty()) {
                if (Thread.currentThread().isInterrupted())
                    return List.of();
                Pose from = queue.remove();
                Pose resting = from;
                Pose below = resting.next[Move.DOWN.ordinal()];
                while (below != null && open[below.index]) {
                    resting = below;
                    below = resting.next[Move.DOWN.ordinal()];
                }
                if (!seenLanding[resting.index]) {
                    seenLanding[resting.index] = true;
                    List<Move> route = keepRoutes ? routeTo(from, start, previous, input) : List.of();
                    choices.add(new Landing(resting.piece, route));
                }
                for (Move move : INPUTS) {
                    Pose to = from.next[move.ordinal()];
                    if (to != null && open[to.index] && previous[to.index] == null) {
                        previous[to.index] = from;
                        input[to.index] = move;
                        queue.add(to);
                    }
                }
            }
            return choices;
        }

        /** Reconstructs the shortest input sequence to the chosen hard drop. */
        private List<Move> routeTo(Pose from, Pose start, Pose[] previous, Move[] input) {
            ArrayDeque<Move> route = new ArrayDeque<>();
            route.add(Move.DROP);
            for (Pose at = from; at != start; at = previous[at.index])
                route.addFirst(input[at.index]);
            return List.copyOf(route);
        }
    }
}
