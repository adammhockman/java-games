package games.numberslide;

import edu.princeton.cs.algs4.In;
import edu.princeton.cs.algs4.StdRandom;
import games.graphics.GameCanvas;

import java.util.ArrayList;
import java.util.Iterator;

/**
 * Class depicting an n x n number slide puzzle board.
 * Maintains the current state of the game by updating the references
 * to tiles in an n by n array.
 */
public class Board {

    /** Fraction of each grid square reserved for the gap between tiles. */
    private static final double TILE_BUFFER = 0.10;

    /** Number of rows and columns. */
    private final int size;

    /** Tiles in row and column order, with a null entry for the blank. */
    private final Tile[][] tiles;

    /** Current row of the blank. */
    private int zeroRow;
    /** Current column of the blank. */
    private int zeroCol;

    /** Tile whose most recent slide is being drawn. */
    private Tile swapTile;

    /** Sum of the distances of the numbered tiles from their goal squares. */
    private int manhattanDistance;

    /** Left edge of the board in drawing coordinates. */
    private double xBoardMin;
    /** Right edge of the board in drawing coordinates. */
    private double xBoardMax;
    /** Lower edge of the board in drawing coordinates. */
    private double yBoardMin;
    /** Upper edge of the board in drawing coordinates. */
    private double yBoardMax;

    /** Whether to draw the tiles in their solved colors. */
    private boolean inverted;

    /** Side length of one tile square in drawing coordinates. */
    private double gridSquareSize;


/* **************************************************************************
 *            * Constructors / Initialization *
 ***************************************************************************/

    /**
     * Main constructor takes an array of Tiles, performs a deep copy,
     * and instantiates with the copied reference.
     * @param tiles an array of Tile depicting the board configuration
     */
    public Board(Tile[][] tiles) {

        // deep copy the input
        this.size = tiles.length;

        // deep copy the tiles
        this.tiles = new Tile[size][size];
        for (int row = 0; row < size; row++) {
            for (int col = 0; col < size; col++) {
                if (tiles[row][col] == null) {
                    zeroRow = row;
                    zeroCol = col;
                    // initialize swapTile to null
                    swapTile = null;
                } else {
                    this.tiles[row][col] = tiles[row][col].copy();
                }
            }
        }

        // default inverted to false
        this.inverted = false;

        cacheDistance();

    }

    /**
     * Constructor takes the name of a board configuration and loads it from
     * disk.
     * @param puzzleFile String puzzle file name
     */
    public Board(String puzzleFile) {

        In in = new In(puzzleFile);
        try {
            this.size = Integer.parseInt(in.readLine());
            this.tiles = new Tile[size][size];
            for (int row = 0; row < size; row++) {
                for (int col = 0; col < size; col++) {
                    int entry = in.readInt();
                    if (entry == 0) {
                        zeroRow = row;
                        zeroCol = col;
                    } else
                        tiles[row][col] = new Tile(entry, size);
                }
            }
        } finally {
            in.close();
        }

        cacheDistance();

    }

    /**
     * Method used to set several relevant drawing parameters.
     * Sets the scale (min and max) for the area where the Board displays.
     * Also computes the grid square size.
     *
     * @param xMin double x-coordinate of left side
     * @param yMin double y-coordinate of bottom
     * @param xMax double x-coordinate of right side
     * @param yMax double y-coordinate of top
     */
    public void setScale(double xMin, double yMin, double xMax, double yMax) {

        this.xBoardMin = xMin;
        this.xBoardMax = xMax;
        this.yBoardMin = yMin;
        this.yBoardMax = yMax;

        this.gridSquareSize = (xBoardMax - xBoardMin) / ((double) size);

    }

    /**
     * Used to flip from inverted to non-inverted when drawing the board.
     * This is a toggle-switch for the board colors.
     */
    public void invert() {

        this.inverted = !inverted;

    }


/* **************************************************************************
 *            * Accessor Methods *
 ***************************************************************************/

    /**
     * Accessor method used to obtain the current row of the zero tile.
     * @return int row of zero tile
     */
    public int getZeroRow() {

        return zeroRow;

    }

    /**
     * Accessor method used to obtain the current column of the zero tile.
     * @return int column of zero tile
     */
    public int getZeroCol() {

        return zeroCol;

    }

    /**
     * Accessor method used to extract a reference to the tile located at
     * (row, col) provided.
     * @param row int row value of tile
     * @param col int column value of tile
     * @return reference to Tile at that location
     */
    public Tile getTile(int row, int col) {

        return tiles[row][col];

    }

    /**
     * Accessor method used to obtain the grid size.
     * @return int number or rows / columns
     */
    public int dimension() {

        return tiles.length;

    }

    /**
     * Takes a snapshot for the solver at the instant the player requests help.
     * The search can move these values independently of the displayed tiles.
     *
     * @return tile numbers in row-major order, with zero for the blank
     */
    int[] tileValues() {

        int[] values = new int[size * size];
        for (int row = 0; row < size; row++) {
            for (int col = 0; col < size; col++) {
                if (tiles[row][col] != null)
                    values[row * size + col] = tiles[row][col].val();
            }
        }
        return values;

    }

    /**
     * Copies the tile arrangement into an independent board.
     *
     * @return a board with the same numbered tiles and blank position
     */
    Board copy() {

        return new Board(tiles);

    }

    /**
     * Accessor method used to obtain the manhattan distance for the current board.
     * Manhattan - sum of Manhattan distances between tiles and goal
     * @return int board manhattan score
     */
    public int manhattan() {

        return manhattanDistance;

    }


/* **************************************************************************
 *            * Tile Swap Methods *
 ***************************************************************************/

    /**
     * Slides the tile at (row, col) into the blank if they share an edge.
     * A successful slide also updates the distance and the tile to animate.
     *
     * @param row int row of tile to swap with zero tile
     * @param col int column of tile to swap with zero tile
     * @return false if the tile can't be swapped, true otherwise
     */
    public boolean zeroSwapTile(int row, int col) {

        if (row < 0 || row >= size || col < 0 || col >= size)
            return false;

        if (Math.abs(row - zeroRow) + Math.abs(col - zeroCol) != 1)
            return false;

        swapTile = tiles[row][col];
        manhattanDistance -= manhattanTileDistance(row, col);
        tiles[zeroRow][zeroCol] = swapTile;
        tiles[row][col] = null;
        manhattanDistance += manhattanTileDistance(zeroRow, zeroCol);

        zeroRow = row;
        zeroCol = col;
        return true;

    }


/* **************************************************************************
 *            * Iterable Methods *
 ***************************************************************************/

    /**
     * Method used to generate all the "neighbors" of a board.
     * A "neighbor" is any one of the boards that results from
     * swapping the blank space with one of the adjacent tiles.
     * @return Iterable of Boards depicting neighboring moves
     */
    public Iterable<Board> neighbors() {

        return new NeighborsIter();

    }

    /**
     * Private nested class used to define an Iterable for the neighbors()
     * implementation.
     * Must provide a way of iterating without altering the current board.
     */
    private class NeighborsIter implements Iterable<Board> {

        private int totalNeighbors;
        private int currentNeighbor;
        private final int[] neighborRows;
        private final int[] neighborCols;

        private int zeroRow;
        private int zeroCol;

        /** Locates the blank before enumerating its adjacent squares. */
        private NeighborsIter() {

            this.totalNeighbors = 0;
            this.currentNeighbor = 0;
            this.neighborRows = new int[4];
            this.neighborCols = new int[4];

            // first we need to determine the row and column of the "0" entry
            this.zeroRow = -1;
            this.zeroCol = -1;

            for (int row = 0; row < size; row++) {
                for (int col = 0; col < size; col++) {
                    if (tiles[row][col] == null) {
                        this.zeroRow = row + 1;
                        this.zeroCol = col + 1;
                    }
                }
            }

        }

        public Iterator<Board> iterator() {

            // store the location of the row positions for each neighbor
            // determine the number of neighbors based on row / column logic
            int neighborRow, neighborCol;

            // left neighbor
            neighborRow = zeroRow;
            neighborCol = zeroCol - 1;
            if (isValidTileLocation(neighborRow, neighborCol)) {
                neighborRows[totalNeighbors] = neighborRow;
                neighborCols[totalNeighbors] = neighborCol;
                totalNeighbors++;
            }

            // right neighbor
            neighborRow = zeroRow;
            neighborCol = zeroCol + 1;
            if (isValidTileLocation(neighborRow, neighborCol)) {
                neighborRows[totalNeighbors] = neighborRow;
                neighborCols[totalNeighbors] = neighborCol;
                totalNeighbors++;
            }

            // top neighbor
            neighborRow = zeroRow - 1;
            neighborCol = zeroCol;
            if (isValidTileLocation(neighborRow, neighborCol)) {
                // System.out.println("Neighbor Location: VALID");
                neighborRows[totalNeighbors] = neighborRow;
                neighborCols[totalNeighbors] = neighborCol;
                totalNeighbors++;
            }

            // bottom neighbor
            neighborRow = zeroRow + 1;
            neighborCol = zeroCol;
            if (isValidTileLocation(neighborRow, neighborCol)) {
                // System.out.println("Neighbor Location: VALID");
                neighborRows[totalNeighbors] = neighborRow;
                neighborCols[totalNeighbors] = neighborCol;
                totalNeighbors++;
            }

            // set current neighbor to 1 (we are labelling neighbors 1 -> n)
            if (totalNeighbors > 0)
                currentNeighbor = 1;

            return new Iterator<>() {

                public boolean hasNext() {

                    if (totalNeighbors == 0)
                        return false;
                    else
                        return (currentNeighbor <= totalNeighbors);

                }

                public Board next() {

                    int neighborRow = neighborRows[currentNeighbor - 1];
                    int neighborCol = neighborCols[currentNeighbor - 1];
                    currentNeighbor++;

                    return swap(neighborRow, neighborCol);

                }

                /**
                 * Creates a neighbor by sliding one tile into the blank.
                 * @param row one-based row of the tile
                 * @param col one-based column of the tile
                 * @return the resulting independent board
                 */
                private Board swap(int row, int col) {

                    // create a new tile arrangement and copy from the Board
                    Tile[][] swapTiles = new Tile[size][size];
                    for (int i = 0; i < size; i++) {
                        for (int j = 0; j < size; j++) {
                            if (tiles[i][j] != null)
                                swapTiles[i][j] = tiles[i][j].copy();
                            else
                                swapTiles[i][j] = null;
                        }
                    }

                    // put the entry into the current zero entry position
                    swapTiles[zeroRow - 1][zeroCol - 1] = swapTiles[row - 1][col - 1];

                    // put the zero entry where (row, col) is entry from above
                    swapTiles[row - 1][col - 1] = null;

                    return new Board(swapTiles);

                }
            };
        }

        /**
         * Checks whether a one-based tile location falls inside the board.
         * @param row one-based row
         * @param col one-based column
         * @return true if the location is on the board
         */
        private boolean isValidTileLocation(int row, int col) {

            boolean validRow = (1 <= row) && (row <= size);
            boolean validCol = (1 <= col) && (col <= size);

            return (validRow && validCol);
        }

    }

    /**
     * Used to obtain a twin of the instance board.
     * A twin is any board that is obtained by exchanging any pair of tiles.
     * Note: The zero entry (blank space) does not count as a tile
     * @return reference to a twin Board
     */
    public Board twin() {

        Tile[][] twinTiles = new Tile[size][size];
        for (int i = 0; i < size; i++) {
            for (int j = 0; j < size; j++) {
                if (tiles[i][j] != null)
                    twinTiles[i][j] = tiles[i][j].copy();
                else
                    twinTiles[i][j] = null;
            }
        }

        // try to swap the first two entries, unless one of them is the zero entry,
        // then swap the last two entries
        int swapRow1 = 0;
        int swapRow2 = 0;

        int swapCol1 = 0;
        int swapCol2 = 1;

        if (tiles[swapRow1][swapCol1] == null || tiles[swapRow2][swapCol2] == null) {
            swapRow1 = size - 1;
            swapRow2 = size - 1;
            swapCol1 = size - 2;
            swapCol2 = size - 1;
        }

        // perform the swap operation
        Tile tmp = twinTiles[swapRow1][swapCol1];
        twinTiles[swapRow1][swapCol1] = twinTiles[swapRow2][swapCol2];
        twinTiles[swapRow2][swapCol2] = tmp;

        return new Board(twinTiles);

    }


/* **************************************************************************
 *            * Simple Drawing Methods *
 ***************************************************************************/

    /**
     * Draws the board on the interactive Number Slide canvas.
     */
    public void draw() {
        draw(StdDrawCanvas.interactive());
    }

    /**
     * Draws the current tile arrangement on the supplied surface.
     *
     * @param canvas destination for the board
     */
    void draw(GameCanvas canvas) {

        // DEBUG - draw grid layout
        // drawOuterGrid(canvas);

        // draw grid squares
        for (int row = 0; row < size; row++) {
            for (int col = 0; col < size; col++)
                drawTile(canvas, row, col);
        }

    }

    /**
     * Private helper method used to draw individual tile at the location provided.
     * Basic design: gold border and text, black inside
     * Inverted basic design: black border and text, gold inside
     *
     * @param canvas destination for the tile
     * @param row int row of tile to be drawn
     * @param col int column of tile to be drawn
     */
    private void drawTile(GameCanvas canvas, int row, int col) {

        if (tiles[row][col] == null)
            return;

        double squareHalfSize = 0.5 * gridSquareSize;
        double xCenter = xBoardMin + squareHalfSize + col * gridSquareSize;
        double yCenter = yBoardMax - squareHalfSize - row * gridSquareSize;

        tiles[row][col].draw(canvas, xCenter, yCenter, gridSquareSize * (1.0 - TILE_BUFFER), inverted);

    }


/* **************************************************************************
 *            * Animated Drawing Methods *
 ***************************************************************************/

    /**
     * Draws one frame of the most recent slide on the interactive canvas.
     *
     * @param t the proportion of the swap progression to be shown
     */
    public void drawAnimated(double t) {
        drawAnimated(StdDrawCanvas.interactive(), t);
    }

    /**
     * Draws the moving tile between its previous square and its destination.
     *
     * @param canvas destination for the board
     * @param t fraction of the slide completed, from zero to one
     */
    void drawAnimated(GameCanvas canvas, double t) {

        // draw grid squares animated
        for (int row = 0; row < size; row++) {
            for (int col = 0; col < size; col++) {
                if (tiles[row][col] != null && tiles[row][col].val() == swapTile.val())
                    drawTileAnimated(canvas, row, col, t);
                else
                    drawTile(canvas, row, col);
            }
        }
    }

    /**
     * Interpolates the tile's position from the current blank to its new square.
     *
     * @param canvas destination for the tile
     * @param endRow the ending position row of swap tile
     * @param endCol the ending position column of swap tile
     * @param t proportion of swap progression to draw
     */
    private void drawTileAnimated(GameCanvas canvas, int endRow, int endCol, double t) {

        double halfWidth = 0.5 * gridSquareSize;

        // start position - current position of zero tile
        int startRow = this.zeroRow;
        int startCol = this.zeroCol;

        // convert to (x,y) coordinates
        double xStart = xBoardMin + halfWidth + startCol * gridSquareSize;
        double yStart = yBoardMax - halfWidth - startRow * gridSquareSize;

        double xEnd = xBoardMin + halfWidth + endCol * gridSquareSize;
        double yEnd = yBoardMax - halfWidth - endRow * gridSquareSize;

        // take proportion t of distance from start to end
        double xCenter = xStart + t * (xEnd - xStart);
        double yCenter = yStart + t * (yEnd - yStart);

        tiles[endRow][endCol].draw(canvas, xCenter, yCenter, gridSquareSize * (1.0 - TILE_BUFFER), inverted);

    }


/* **************************************************************************
 *            * Distance Methods *
 ***************************************************************************/

    /**
     * Recalculates the total Manhattan distance of the numbered tiles.
     * A subsequent slide updates just the contribution of the moved tile.
     */
    public void cacheDistance() {

        int totalDistance = 0;

        // sum the distance for each tile in the board
        for (int i = 0; i < size; i++) {
            for (int j = 0; j < size; j++)
                totalDistance += manhattanTileDistance(i, j);
        }

        this.manhattanDistance = totalDistance;

    }

    /**
     * Private helper method used to calculate the manhattan distance of a single
     * tile location.
     *
     * @param row int row of tile to calculate
     * @param col int column of tile to calculate
     * @return int manhattan distance of tile at (row,col)
     */
    private int manhattanTileDistance(int row, int col) {

        // check for zero tile (empty space) location
        if (tiles[row][col] == null)
            return 0;

        // subtract 1 to account for empty space coming last and 1 going first
        int val = tiles[row][col].val() - 1;

        // get distance from goal horizontally and vertically
        int goalRow = val / size;
        int goalCol = val % size;

        return Math.abs(row - goalRow) + Math.abs(col - goalCol);

    }

    /**
     * Used to establish equality between the current board state and the goal state.
     * @return true if the goal is in the target position
     */
    public boolean isGoal() {

        for (int row = 0; row < size; row++) {
            for (int col = 0; col < size; col++) {
                // calculate the "correct" entry based on indices
                // shift 1 to account for empty space going last
                int goalEntry = (size * row + col) + 1;

                // we don't check the final location (empty space)
                if (goalEntry == size * size)
                    break;

                // if the Tile is null (i.e. the empty space) before the final
                // index, return false
                if (tiles[row][col] == null)
                    return false;

                // finally check based on value
                if (tiles[row][col].val() != goalEntry)
                    return false;
            }
        }
        return true;
    }

    /**
     * Used to compare two board instances to see if their tile configurations are the same.
     * @param y Object is cast immediately to type Board
     * @return true if tile configurations are identical (based on tile values)
     */
    public boolean equals(Object y) {

        // cast y to type Board
        if (y == null || !y.getClass().equals(Board.class))
            return false;
        Board yBoard = (Board) y;

        // check size compatibility
        if (size != yBoard.dimension())
            return false;

        // compare each tile by value
        for (int row = 0; row < size; row++) {
            for (int col = 0; col < size; col++) {
                Tile a = tiles[row][col];
                Tile b = yBoard.getTile(row, col);

                // if either is null, but both aren't
                if (a == null || b == null) {
                    if (!(a == null && b == null))
                        return false;
                }
                else if (a.val() != b.val())
                    return false;
            }
        }
        return true;

    }


/* **************************************************************************
 *    Static methods
 * *************************************************************************/

    /**
     * Creates an ungraded 3x3 shuffle, correcting its parity when necessary.
     * For larger sizes the default difficulty is Medium. The player menu
     * supplies an explicit difficulty to {@link #createBoard(int, Difficulty)}.
     *
     * @param size number of rows and columns
     * @return starting board, or null for an unsupported size
     */
    public static Board createBoard(int size) {

        if (size == 4 || size == 5)
            return createBoard(size, Difficulty.MEDIUM);

        if (size == 3) {
            Tile[][] tiles = new Tile[size][size];
            ArrayList<Integer> tileValues = new ArrayList<>();
            for (int i = 0; i < size * size; i++) {
                tileValues.add(i);
            }

            for (int row = 0; row < size; row++) {
                for (int col = 0; col < size; col++) {
                    int randIndex = StdRandom.uniformInt(tileValues.size());
                    int val = tileValues.remove(randIndex);
                    if (val == 0)
                        tiles[row][col] = null;
                    else
                        tiles[row][col] = new Tile(val, size);
                }
            }

            Board board = new Board(tiles);
            if (!Solver.isSolvable(board.tileValues(), size))
                return board.twin();
            return board;
        }

        return null;

    }

    /**
     * Starts a puzzle with a previously measured shortest solution in the selected range.
     *
     * @param size side length, from three to five
     * @param difficulty difficulty chosen by the player
     * @return an independent board ready for play
     * @throws IllegalArgumentException if the size or difficulty is unsupported
     */
    public static Board createBoard(int size, Difficulty difficulty) {

        if (size < 3 || size > 5 || difficulty == null)
            throw new IllegalArgumentException("Choose a grid size from 3 to 5 and a difficulty.");
        return PuzzleCorpus.choose(size, difficulty);

    }

    /**
     * Private helper method used to generate new puzzle boards.
     * Creates a game board in the goal position. This can then
     * be used to perform random swaps to achieve different boards
     * of various difficulty level.
     * @param size int number of rows and columns
     * @return reference to the goal board
     */
    public static Board identity(int size) {

        Tile[][] tiles = new Tile[size][size];

        for (int row = 0; row < size; row++) {
            for (int col = 0; col < size; col++) {
                int goalEntry = row * size + col + 1;
                tiles[row][col] = new Tile(goalEntry, size);
            }
        }
        tiles[size-1][size-1] = null;
        return new Board(tiles);

    }

/* **************************************************************************
 *    Debug methods
 * *************************************************************************/

    // DEBUG: string representation of this board
    /*
    public String toString() {
        // visual depiction of tile arrangement
        StringBuilder tilesString = new StringBuilder();

        // first print the board size on line 1
        tilesString.append(tiles.length);
        tilesString.append("\n");

        for (int i = 0; i < tiles.length; i++) {
            for (int j = 0; j < tiles[i].length; j++) {
                if (tiles[i][j] == null)
                    tilesString.append(String.format("%2d ", 0));
                else
                    tilesString.append(String.format("%2d ", tiles[i][j].val()));
            }
            tilesString.append("\n");
        }

        return tilesString.toString();
    }
     */

    // DEBUG - testing the layout
    /*
    private void drawOuterGrid(GameCanvas canvas) {

        canvas.setPenColor(Color.BLACK);
        canvas.setPenRadius(0.002);

        // first draw rows
        for (int row = 0; row <= size; row++) {
            double y = yBoardMin + row * gridSquareSize;
            canvas.line(xBoardMin, y, xBoardMax, y);
        }

        // then draw columns
        for (int col = 0; col <= size; col++) {
            double x = xBoardMin + col * gridSquareSize;
            canvas.line(x, yBoardMin, x, yBoardMax);
        }

    }
     */

}
