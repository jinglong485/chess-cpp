# Writing a Chess Engine in Java: a test-driven tutorial

Build a chess engine from scratch in modern Java, one chapter at a time. Each chapter has a tutorial and a set of JUnit 5 tests. About half the tests are written for you; the other half are yours to finish. By the end, your engine:

- knows every rule of chess, including castling, en passant, promotion and the fifty-move rule
- evaluates positions using material and piece placement
- searches 8–10 moves deep in a few seconds, with alpha-beta and its standard improvements
- plays against you in the terminal, **and** inside any chess GUI that supports the UCI protocol

The engine itself uses only the Java standard library. JUnit 5 is downloaded automatically by Maven and used only by the tests.

## Quick start

```bash
mvn test-compile                 # first run downloads JUnit 5
mvn test -Dgroups=ch02           # Chapter 2's tests: red until you write the code
```

Then open [Chapter 1](01-overview/README.md).

## How it works

```
src/main/java/chess/
  Constants.java   GIVEN   piece codes, flags, search constants, square helpers
  Position.java    GIVEN   the Position class (board, side, castling, ep, clocks)
  Move.java        GIVEN   the Move record (from, to, promo)
  Main.java        GIVEN   the CLI program: show / perft / divide / play / UCI
  Chess.java       YOURS   starts as placeholders returning dummy values, so everything builds
  Engine.java      YOURS   the search engine class (Chapters 7 and 9)
src/test/java/chess/
  TestHelpers.java GIVEN   shared test helpers
  chNN/*.java      MIXED   each chapter's JUnit 5 tests (half given, half TODO)
NN-chapter/
  README.md                the tutorial for that chapter
```

For each chapter:

1. Read the chapter's `README.md`.
2. Replace the chapter's placeholders in `src/main/java/chess/Chess.java` (and `Engine.java` in Chapters 7 & 9) with real code.
3. Finish the `TODO` tests in `src/test/java/chess/chNN/`. Each says exactly what to check. Delete its `abort(...)` line when done.
4. Run `mvn test -Dgroups=chNN` until it reports **0 failed, 0 errors, 0 skipped**.

## Chapters

| # | Chapter | Test command | Given / TODO tests |
|---|---|---|---|
| 1 | [Overview & setup](01-overview/README.md): architecture, building, JUnit 5 in five minutes | — | — |
| 2 | [Board representation & FEN](02-board-representation/README.md) | `mvn test -Dgroups=ch02` | 7 / 6 |
| 3 | [Move generation](03-move-generation/README.md) | `mvn test -Dgroups=ch03` | 14 / 12 |
| 4 | [Making moves & perft testing](04-make-move-and-perft/README.md) ← *the most important chapter* | `mvn test -Dgroups=ch04` | 27 / 12 (+ 6 slow tests) |
| 5 | [Evaluation](05-evaluation/README.md) | `mvn test -Dgroups=ch05` | 5 / 4 |
| 6 | [Minimax & alpha-beta](06-search-basics/README.md) | `mvn test -Dgroups=ch06` | 5 / 5 |
| 7 | [Quiescence, move ordering, iterative deepening](07-search-improvements/README.md) | `mvn test -Dgroups=ch07` | 7 / 5 |
| 8 | [Console play & the UCI protocol](08-interfaces/README.md) | `mvn test -Dgroups=ch08` | 5 / 5 |
| 9 | [Hashing, transposition tables, pruning](09-next-steps/README.md) | `mvn test -Dgroups=ch09` | 8 / 4 |

Some TODOs are *additions* rather than separate tests: extra perft positions, extra symmetry positions, an extra mate puzzle. Each chapter's README lists them.

Run every chapter at once with `mvn test`. Finished chapters should stay green as you continue.

## Requirements

- JDK 17 or newer
- Apache Maven 3.8+ (or an IDE with Maven support, such as IntelliJ IDEA or VS Code)
- Internet access on the first build, to download JUnit 5. For offline builds, see Chapter 1.

You should be comfortable with Java basics (classes, records, arrays, `List`, `ArrayList`, recursion) and know the rules of chess. You don't need to be a strong player.

## Time estimate

| Chapters | Typical time |
|---|---|
| 1–4 (rules) | 1–3 evenings. Debugging move generation is the slowest part. |
| 5–7 (the "AI") | 1–2 evenings |
| 8 (interface) | 1 evening |
| 9 (advanced) | As long as you like. This is where engine authors spend years. |

## About the starter code

Every chapter's code snippets fit together into a complete engine where all tests pass (including the 6 slow perft tests in Chapter 4). The reference implementation and completed TODO tests aren't included, so the work stays yours.

## Reference

The [Chess Programming Wiki](https://www.chessprogramming.org/Main_Page) is the main reference for this field. Every chapter links to the relevant pages.
