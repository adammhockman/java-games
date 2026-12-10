# Number Slide puzzle corpus

Choose a board size and difficulty, then select **Start puzzle**. Each new game picks uniformly from the distinct layouts in that group. The menu remembers your choices until you close Number Slide.

| Difficulty | Fewest slides to the goal |
|---|---|
| Easy | 1–12 |
| Medium | 13–24 |
| Hard | 25 or more |

The move count measures the starting position. **Solve** finds a shortest route from wherever the player has moved since then. **Cancel** stops the search or the replay.

## Build boards on demand

The `generateCorpus` Gradle task runs [BoardGenerator.java](../tools/java/games/numberslide/BoardGenerator.java). From the repository root, this PowerShell command writes a 4×4 corpus under `build/corpus/`. The game continues using the files bundled under `src/main/resources/puzzles/corpus/` until you replace them.

```powershell
.\gradlew.bat generateCorpus --args="--size 4 --count 250 --seed 42"
```

`--count` is the minimum number of unique layouts **per difficulty**. `--seed` makes runs repeatable with the same generator, options, and inputs. `--output` selects the destination file. For existing puzzle files, pass their directory with `--originals`. The tool keeps each distinct playable layout of the requested size and grades it again. If a difficulty already exceeds the minimum, it keeps the extra boards. Use `--args="--help"` for the defaults.

The generator starts at the goal and slides random adjacent tiles into the blank, skipping the move that would immediately undo the last slide. Every candidate therefore has a solution. The length of the walk steers generation toward the requested difficulty. The IDA* solver measures the actual shortest route before the generator accepts a board. This grading runs offline. Opening the game only loads and selects a layout.

## Rebuild the bundled corpus

These are the inputs for the version in the game. The 4×4 and 5×5 commands include the original 600 puzzle files. Changing the seed or minimum count gives you a different collection. Each successful command replaces one complete output file.

```powershell
.\gradlew.bat generateCorpus --args="--size 3 --count 1000 --seed 42 --output src/main/resources/puzzles/corpus/3x3.txt"
.\gradlew.bat generateCorpus --args="--size 4 --count 250 --seed 42 --originals number-slide/puzzles/puzzle4x4 --output src/main/resources/puzzles/corpus/4x4.txt"
.\gradlew.bat generateCorpus --args="--size 5 --count 250 --seed 42 --originals number-slide/puzzles/puzzle5x5 --output src/main/resources/puzzles/corpus/5x5.txt"
.\gradlew.bat runDev --args="number-slide"
```

Each text row starts with the optimal move count, followed by the tile numbers in reading order, with zero for the blank. The headless check solves and replays every row, checks for duplicates, and exercises all nine menu choices. For a desktop build with the new boards, run `.\gradlew.bat packageDesktop`.
