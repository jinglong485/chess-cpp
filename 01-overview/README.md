# Chapter 1 — Overview & Setup

## What is a chess engine, really?

A chess engine answers one question: **"Given this position, what is the best move?"** It does this by combining three components:

```
                ┌──────────────────────────────┐
                │   Interface (console / UCI)   │   ← talks to you or a GUI
                └──────────────┬───────────────┘
                               │ "find a move"
                ┌──────────────▼───────────────┐
                │            Search             │   ← looks ahead: "if I play this,
                │  (alpha-beta, quiescence...)  │      they play that, then I..."
                └───────┬──────────────┬────────┘
                        │              │
          "what moves?" │              │ "how good is this?"
                ┌───────▼──────┐ ┌─────▼────────┐
                │ Board + Move │ │  Evaluation  │
                │  generation  │ │              │
                └──────────────┘ └──────────────┘
```

1. **Board & move generation**: stores a position and lists every legal move. This is pure rules, with no intelligence.
2. **Evaluation**: looks at a single position, *without* looking ahead, and returns a number: "White is ahead by 1.5 pawns."
3. **Search**: explores the tree of possible move sequences, using the evaluation at the leaves, and picks the move that leads to the best outcome *assuming the opponent also plays well*.

An important insight: **the "intelligence" comes mostly from search, not evaluation.** A very simple evaluation (just count material) combined with a deep search already plays decent chess. Engine strength comes mainly from searching deeper and smarter.

## Design decisions for this series

There are many ways to build an engine. These tutorials choose **clarity first**, while keeping the design fast enough to play well.

### Board representation: a 64-square array

| Approach | Idea | Pros | Cons |
|---|---|---|---|
| **8×8 array (mailbox)** ← *we use this* | `int[] board = new int[64]`, one entry per square | Easy to understand and debug | Slower than bitboards |
| 0x88 | 128-entry array, with off-board detection via a bit trick | Fast edge detection | Slightly confusing indexing |
| Bitboards | One 64-bit `long` per piece type, with bit operations | Very fast; used by top engines | Steep learning curve |

A 64-square array is the right place to start. Chapter 9 explains bitboards when you're ready.

### Making moves: copy-make

When the search tries a move, it needs the resulting position. There are two strategies:

- **Make/unmake**: modify the position in place, then reverse the change afterwards. This is fast, but the "unmake" step is a classic source of bugs.
- **Copy-make** ← *we use this*: copy the whole position with `pos.copy()`, then apply the move to the copy. The original is never modified, so there's nothing to undo. A `Position` holds a 64-int array plus five `int`s, so `System.arraycopy` copies it in nanoseconds and the JVM's young-generation GC reclaims short-lived copies cheaply.

### Piece encoding: signed integers

White pieces are positive and Black pieces are negative: `+1` = white pawn, `-6` = black king, and `0` = empty square. This makes "is this my piece?" a single multiplication: `piece * side > 0`.

### Side-relative scores (negamax)

The evaluation always returns the score **from the point of view of the side to move**. This lets the search use one function for both players instead of separate "maximize" and "minimize" code (Chapter 6 explains why).

## The project

This tutorial is a standard Maven project that you build on as you go:

```
chess-engine-java/
├── README.md                            ← start here
├── pom.xml                              ← Maven build (Java 17 + JUnit 5 for tests)
├── src/
│   ├── main/java/chess/
│   │   ├── Constants.java               ← GIVEN: piece codes, flags, search constants, square helpers
│   │   ├── Position.java                ← GIVEN: Position state + copy() / reset()
│   │   ├── Move.java                    ← GIVEN: Move record (from, to, promo)
│   │   ├── Main.java                    ← GIVEN: CLI program (show / perft / divide / play / UCI)
│   │   ├── Chess.java                   ← YOURS: placeholder methods you replace, chapter by chapter
│   │   └── Engine.java                  ← YOURS: the search engine class (Chapters 7 & 9)
│   └── test/java/chess/
│       ├── TestHelpers.java             ← GIVEN: small helpers shared by all tests
│       ├── ch02/BoardTest.java          ← Chapter 2 tests
│       ├── ch03/MoveGenTest.java        ← Chapter 3 tests
│       └── ...one package per chapter, up to ch09
├── 01-overview/README.md                ← this chapter
├── 02-board-representation/README.md    ← Chapter 2 tutorial
└── ...one folder per chapter, up to 09-next-steps
```

### How you work through a chapter

1. **Read** the chapter's `README.md`.
2. **Implement** the chapter's methods in `src/main/java/chess/Chess.java` (and `Engine.java` in Chapters 7 and 9). Every method already exists as a placeholder returning a dummy value (`return false;`, `return 0;`...), so the project compiles from day one. Replace placeholders with real code as the chapter explains.
3. **Finish the tests.** About half of each chapter's tests are written for you. The rest are marked `TODO`: each has a comment saying exactly what to check, and an `abort("TODO: write this test");` line that you delete once you've written the assertions.
4. **Compile and run** that chapter's tests until they're all green, then move on.

`Constants.java`, `Position.java`, `Move.java`, and `Main.java` are given so that the tests and your code agree on names and signatures from the start. They're still your files—for example, Chapter 9 has you extend `Engine.java` with new fields and helpers.

> **About dependencies:** the engine (`src/main/java/`) uses only the Java standard library. JUnit 5 is downloaded automatically by Maven and scoped to `test` only.

## Building and running

You need **JDK 17 or newer** and **Maven 3.8+**.

```bash
mvn compile                  # compiles src/main/java into target/classes
mvn package -DskipTests      # builds target/chess-engine-java-1.0-SNAPSHOT.jar
```

Run the engine from the command line:

| Command | What it does |
|---|---|
| `java -cp target/classes chess.Main show` | Prints the start position (Chapter 2+) and legal moves (Chapter 4+) |
| `java -cp target/classes chess.Main perft 5` | Runs perft to depth 5 (Chapter 4+) |
| `java -cp target/classes chess.Main divide 3` | Runs perft split by root move (Chapter 4+) |
| `java -cp target/classes chess.Main play` | Plays a console game against your engine (Chapter 8+) |
| `java -cp target/classes chess.Main` | Starts UCI mode for chess GUIs (Chapter 8+) |

You can also run the packaged JAR directly: `java -jar target/chess-engine-java-1.0-SNAPSHOT.jar show`.

### Running tests

Each chapter's test class is annotated with `@Tag("ch02")` … `@Tag("ch09")`, so Maven Surefire can run one chapter or all of them:

```bash
mvn test -Dgroups=ch02                          # Chapter 2's tests only
mvn test                                        # every chapter (skips slow deep perft tests)
mvn test -Dtest=BoardTest#squaresFileAndRank    # a single test method
mvn test -Dgroups=slow -DexcludedGroups=        # Chapter 4's slow deep perft tests
```

When you first run `mvn test -Dgroups=ch02`, before writing any code, most given tests fail and TODO tests are reported as skipped. (Two given tests already pass by accident: `squaresFileAndRank` only uses the helpers in `Constants.java`, and `fenRejectsUnknownPieceLetter` expects `false`, which the placeholder happens to return.)

```
Tests run: 13, Failures: 5, Errors: 0, Skipped: 6
```

Your goal in each chapter: **0 failures, 0 errors, 0 skipped.** Earlier chapters should stay green too. Run `mvn test` now and then to be sure a change didn't break something you finished earlier.

### Debugging in Java

Unlike C++, Java checks every array index at runtime automatically—accessing `board[64]` or `board[-1]` immediately throws an `ArrayIndexOutOfBoundsException` with the exact file and line number. You can also turn on `assert` statements with `java -ea` (for example, to check incremental Zobrist hashes in Chapter 9).

### No internet on the build machine?

Run `mvn dependency:go-offline` once while online to cache JUnit 5 in `~/.m2/repository`, then pass `-o` (offline mode) on later builds:

```bash
mvn -o test -Dgroups=ch02
```

## JUnit 5 in five minutes

You'll write about half the tests yourself, so here is everything you need.

### A test

```java
@Test
void squaresFileAndRank() {
    assertEquals("a1", squareName(0));
}
```

### Common assertions

All assertions are static imports from `org.junit.jupiter.api.Assertions.*`:

| Assertion | Meaning |
|---|---|
| `assertEquals(expected, actual)` | Values are equal (**expected first, actual second!**) |
| `assertNotEquals(unexpected, actual)` | Values differ |
| `assertTrue(cond)` / `assertFalse(cond)` | Boolean check |
| `assertNotNull(obj)` / `assertNull(obj)` | Null check (used for `parseMove` in Chapter 8) |
| `assertArrayEquals(expected, actual)` | Element-by-element array equality |

> **Argument order:** JUnit puts the **expected** value first and the **actual** value second (`assertEquals("a1", squareName(0))`), so failure messages read `expected: <a1> but was: <>`.

### Adding context to a failure

Every assertion accepts an optional message (or lazy `() -> ...` lambda) as its last argument, printed only when the assertion fails. In a loop, this tells you *which* case broke:

```java
assertFalse(inCheck(next, pos.side), () -> fen + " " + moveToString(m));
```

### Setup per test: `@BeforeEach`

JUnit 5 creates a **fresh instance** of the test class for every `@Test` method, and runs `@BeforeEach` before each one, so tests cannot leak state into each other:

```java
class SearchTest {
    private Engine engine;

    @BeforeEach
    void setUp() {
        engine = new Engine();
    }

    @Test
    void capturesAHangingQueen() {
        // `engine` is fresh here
    }
}
```

### Parameterized tests: `@ParameterizedTest`

When the same check runs over many inputs (perft positions, mate puzzles, symmetry FENs), write it once and list the inputs. Each input shows up as a separate test case:

```java
@ParameterizedTest
@ValueSource(strings = {
        "rnbqkbnr/pppppppp/8/8/4P3/8/PPPP1PPP/RNBQKBNR b KQkq e3 0 1",
        "7k/8/8/8/4K3/8/8/8 w - - 0 1"
})
void mirroredPositionScoresTheSame(String fen) {
    Position pos = fromFen(fen);
    assertEquals(evaluate(pos), evaluate(mirror(pos)));
}
```

When each case needs multiple parameters (such as `(name, fen, depth, nodes)` in Chapter 4), use `@MethodSource` returning a `Stream<Arguments>`:

```java
static Stream<Arguments> quickCases() {
    return Stream.of(
            Arguments.of("Start", START, 1, 20L),
            Arguments.of("Start", START, 2, 400L)
    );
}

@ParameterizedTest(name = "{0} depth {2}")
@MethodSource("quickCases")
void quickPerftMatchesReference(String name, String fen, int depth, long expectedNodes) {
    assertEquals(expectedNodes, perft(fromFen(fen), depth));
}
```

### Skipped and tagged tests

- `abort("TODO: write this test");` (from `Assumptions`) stops a test and reports it as **skipped**. The TODO tests use this so they show up in Maven's summary as a to-do list.
- `@Tag("slow")` marks expensive tests (Chapter 4's deep perft cases). `pom.xml` excludes the `slow` tag by default; override it with `mvn test -Dgroups=slow -DexcludedGroups=`.

### The shared helpers

`src/test/java/chess/TestHelpers.java` gives every chapter's tests a few shortcuts:

| Helper | What it does |
|---|---|
| `fromFen(fen)` | Loads a FEN, failing the test if it doesn't parse |
| `pieceAt(pos, "e4")` | The piece on a named square |
| `pseudoMoves(pos)` | `generateMoves()` as a return value |
| `containsMove(moves, "e2e4")` | Whether a move list contains a move |
| `movesFrom(moves, "e2")` | Only the moves starting on that square |
| `findMove(pos, "e2e4")` | The legal move with that text (fails the test if it's not legal) |
| `playMoves(pos, "e2e4 e7e5")` | Plays several moves and returns the new position |
| `mirror(pos)` | Flips the board and swaps colors: a correct engine must treat both versions the same |
| `CaptureStdout` | Inside `try (CaptureStdout c = new CaptureStdout())`, collects everything printed to `System.out` |

### Checking that your tests catch bugs

A test suite that never fails is useless. Every now and then, plant a bug on purpose (flip a sign, delete a line) and check that some test goes red. If none does, you've found a test worth writing.

## The milestone plan

Work through these in order. Don't start the next one until the current chapter's tests pass.

| Chapter | Milestone | Tests |
|---|---|---|
| 2 | Load a FEN string and print the board | `mvn test -Dgroups=ch02` |
| 3 | Generate moves for each piece type | `mvn test -Dgroups=ch03` |
| 4 | Perft numbers match the published values ← *the most important milestone in the series* | `mvn test -Dgroups=ch04` |
| 5 | Evaluation returns 0 for the starting position, and is symmetric | `mvn test -Dgroups=ch05` |
| 6 | The engine finds mate in 1 | `mvn test -Dgroups=ch06` |
| 7 | The engine searches against a time limit and finds mate in 2 | `mvn test -Dgroups=ch07` |
| 8 | You can play a game against it, and it speaks UCI | `mvn test -Dgroups=ch08` |
| 9 | Hashing and repetition detection work; pick improvements and measure them | `mvn test -Dgroups=ch09` |

## How strong will it be?

With Chapters 1–8 the engine plays solid tactical chess. It won't hang pieces, and it will punish you for hanging yours. Most casual players will find it hard to beat. Chapter 9's features roughly double its search depth and make it dramatically stronger in engine-vs-engine matches.

## Further reading

- [Chess Programming Wiki — Getting Started](https://www.chessprogramming.org/Getting_Started)
- [Board Representation](https://www.chessprogramming.org/Board_Representation)

**Next:** [Chapter 2 — Board Representation & FEN](../02-board-representation/README.md)
