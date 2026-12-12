# Running Java Games

Use `.\gradlew.bat runDev` for every automated or delegated UI run. On macOS or Linux, use `./gradlew runDev`. The task runs headless, checks the dashboard and games, and prints a directory of PNGs. To exercise one target, append `--args="dashboard"`, `--args="tetris"`, `--args="number-slide"`, or `--args="lights-out"`.

The IntelliJ **Java Games** configuration, Gradle `run`, packaged executable, and desktop shortcut open real windows and are for the person playing. For new UI checks, extend the exercises in `tools/java`, render to memory, and dispatch input to the game code in process. If an exercise needs the interactive desktop, leave that check for the user. Keep unattended runs headless even when troubleshooting.
