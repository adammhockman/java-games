# Java Games

Choose a game from the dashboard. Each game opens in its own window. Closing a game makes its tile available again. Closing the launcher ends any games it started.

## Open in IntelliJ IDEA

1. Choose **File → Open** and select the repository root (the folder containing `settings.gradle`).
2. Use the shared **Azul Zulu 25** installation as the project SDK and Gradle JVM. On this Windows checkout it is the IntelliJ SDK named **25**, Zulu **25.0.3**. Keep the **Gradle Wrapper** selected and let the project sync.
3. In the run dropdown, choose **Java Games** and click **Run**.

The wrapper pins Gradle 9.9.4 and checks the downloaded distribution's SHA-256. The build requests an Azul Java 25 toolchain. To select a particular installation for this checkout, set `org.gradle.java.home` to its absolute path in the root's local, Git-ignored `gradle.properties`. The games use the [Princeton Algorithms library](libraries/README.md).

## Run from the terminal

From the root on Windows, open the dashboard with

```powershell
.\gradlew.bat run
```

On macOS or Linux, use `./gradlew run`. The wrapper downloads Gradle on its first run.

## Develop without opening a window

The game lives in `src/main/`. The corpus generator and headless game checks live in [tools/java](tools/java), and the Windows packaging script and icon live in [tools/packaging](tools/packaging).

```powershell
.\gradlew.bat runDev
.\gradlew.bat runDev --args="tetris"
```

The first command paints the dashboard, exercises every game tile, and runs gameplay checks for each game. The second exercises Tetris on its own. Choose `dashboard` to preview the library or supply a game ID such as `connect-four` to exercise one game. Each invocation prints its own folder under `build/dev-preview/` with PNGs of what it drew.

The developer task runs Java in headless mode. Swing paints the dashboard into an image, and the games send their drawing commands to an in-memory Java 2D canvas. Scripted moves call the game's own handlers. IntelliJ **Java Games** and the desktop shortcut still open the playable dashboard. Unattended runs, including Codex and Claude Code agent sessions, are blocked at the windowed entry points.

## Launch from the Windows desktop

```powershell
.\gradlew.bat packageDesktop
```

Double-click **Java Games** on your desktop to open the dashboard. The shortcut points to `build\jpackage\Java Games\Java Games.exe`. Keep that folder together because it contains the executable, games, artwork, puzzles, and the bundled Java runtime. After editing the games, close the app and run the same command to refresh the image and shortcut. A Gradle `clean` removes the image, and `packageDesktop` recreates it.

For an app image without a desktop shortcut, run `.\gradlew.bat packageDesktop -PdesktopShortcut=false`. The script-based distribution is also available with `installDist`.

## Number Slide puzzles

Choose a board size and difficulty, then select **Start puzzle**. To build new starting boards or reproduce the bundled collection, follow the [Number Slide corpus guide](docs/number-slide-corpus.md).

## Tetris auto play

Select **Start Auto Play** on the opening screen or during a round. The auto player searches legal placements for the falling piece and the visible next piece. It favors line clears and avoids holes, tall stacks, and uneven surfaces. It plays one input at a time under normal gravity. Select **Stop Auto Play** to take over the current piece.

## Lights Out

Choose a grid from 3×3 to 7×7. Click a switch beneath a bulb to flip that bulb and each bulb directly connected to it by a wire. A wire glows when both ends are lit. Light every bulb to complete the circuit. **New circuit** deals fresh wiring and a solvable starting pattern at the current size.

## Connect Four

Choose an opponent difficulty and drop counters into the seven-column rack. Make an unbroken line of four horizontally, vertically, or diagonally before the computer does.

## Tower Defense

Open **Tower Defense** to play **Glasshouse Guard**. Spend dew on thorn spires, slowing frost bells, or sun orchids with splash damage. The dotted line shows the route to the Heartbloom. Placing or uprooting a plant changes the route, even during a wave. Keep a passage open and protect the Heartbloom through all six waves.

## Boggle

Choose a rival and start a three-minute round. Type a word and press Enter, or drag across neighboring dice and release. Use each die at most once per word. A Qu face supplies both letters. Longer words score more, and words both sides find cancel at the bell. Select a scorecard word to retrace it on the tray.

The game validates words offline using the public-domain [ENABLE word list](src/main/resources/boggle/NOTICE.txt).

## Add a game

Put the game's Java classes in a package under `src/main/java/games/`. Give it a `public static void start()` method, add its landscape cover under `src/main/resources/arcade/`, and add one entry to the game list in [Launcher.java](src/main/java/games/launcher/Launcher.java). The new game automatically gets a playable tile in the dashboard.

The launcher runs each game in its own JVM so the dashboard can manage its window independently. To debug a game in IntelliJ, run `games.launcher.Launcher` with `--game` followed by its registered ID, for example `--game connect-four`. This uses the same startup method as clicking its tile.
