# Princeton Algorithms

Tetris uses Princeton's `Draw` canvas and `DrawListener` for window-specific input. Number Slide uses `StdDraw`, as well as the library's puzzle file reader, random number generator, and A* search data structures. The JAR contains the matching Java sources and their license notices. [Princeton Algorithms library](https://algs4.cs.princeton.edu/code/)

Princeton publishes this JAR at an unversioned URL. The repository pins the downloaded file by content so each checkout builds with the same library.

| File | Upstream download | SHA-256 |
| --- | --- | --- |
| `algs4.jar` | [Princeton distribution](https://algs4.cs.princeton.edu/code/algs4.jar) | `034569aa0b12fc5480127f4803b50fda34d71caea3da476b1a4f2a9bb29e2176` |

To refresh the snapshot, download the upstream JAR, check its hash with `Get-FileHash libraries/algs4.jar` from the repository root, update the hash here, and build and run both games.
