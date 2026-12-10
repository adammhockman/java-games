package games.graphics;

import java.awt.GraphicsEnvironment;

/** Check before creating a window or initializing a window-owning graphics library. */
public final class WindowedSession {
    private WindowedSession() {}

    public static void requireInteractive() {
        if ("1".equals(System.getenv("JAVA_GAMES_UNATTENDED"))
                || System.getenv("CODEX_THREAD_ID") != null
                || "1".equals(System.getenv("CLAUDECODE"))
                || GraphicsEnvironment.isHeadless()) {
            throw new IllegalStateException("Windowed Java Games launch blocked. Use gradlew runDev for an offscreen run.");
        }
    }
}
