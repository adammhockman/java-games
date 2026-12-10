package games.numberslide;

/** Starts Number Slide and runs its game loop on the caller's thread. */
public final class NumberSlideGame {
    private NumberSlideGame() {}

    public static void start() {
        new ThreadNumberGame().run();
    }
}
