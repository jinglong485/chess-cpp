# Chapter 8 — Console Play & the UCI Protocol

**Goal:** actually *use* your engine, in two ways:

1. **Console mode**: play against it in the terminal.
2. **UCI mode**: plug it into a real chess GUI with a graphical board, clocks, and engine-vs-engine matches.

**Where the code goes:** implement `parseMove`, `playConsole` and `uciLoop` in `src/main/java/chess/Chess.java`. `Main.java` (given) already calls them.

## 8.1 Parsing a user's move

The simplest robust approach: generate all legal moves, convert each one to text, and compare. That avoids writing a separate parser, and anything illegal is rejected automatically. Return `null` when the text doesn't match any legal move.

```java
public static Move parseMove(Position pos, String text) {
    if (text == null) return null;
    String lower = text.trim().toLowerCase();
    List<Move> moves = legalMoves(pos);
    for (Move m : moves) {
        if (moveToString(m).equals(lower)) return m;
    }
    for (Move m : moves) {                           // "e7e8" means "e7e8q"
        if (moveToString(m).equals(lower + "q")) return m;
    }
    return null;
}
```

The second loop is a convenience: if someone types a promotion without a piece, assume a queen.

## 8.2 Console mode

The game loop:

1. Print the board.
2. Check for the end of the game: checkmate, stalemate, or the fifty-move rule.
3. On the human's turn, read and apply a move (or `undo`/`quit`).
4. On the engine's turn, call `think()` and apply its move.

Copy-make makes **undo** trivial: keep a list of previous positions and go back to one.

```java
public static void playConsole(int thinkMs) {
    Position pos = new Position();
    loadFen(pos, START_FEN);
    List<Position> history = new ArrayList<>();
    Engine engine = new Engine();
    BufferedReader in = new BufferedReader(new InputStreamReader(System.in));

    try {
        System.out.print("Play as (w)hite or (b)lack? ");
        System.out.flush();
        String answer = in.readLine();
        int human = (answer != null && !answer.isEmpty()
                && Character.toLowerCase(answer.charAt(0)) == 'b') ? BLACK : WHITE;

        while (true) {
            printBoard(pos);
            List<Move> moves = legalMoves(pos);
            if (moves.isEmpty()) {
                if (inCheck(pos, pos.side)) {
                    System.out.println((pos.side == WHITE ? "Black" : "White") + " wins by checkmate.");
                } else {
                    System.out.println("Stalemate.");
                }
                break;
            }
            if (pos.halfmove >= 100) {
                System.out.println("Draw by the fifty-move rule.");
                break;
            }

            if (pos.side == human) {
                System.out.print("Your move (e.g. e2e4), 'undo' or 'quit': ");
                System.out.flush();
                String line = in.readLine();
                if (line == null || line.trim().equals("quit")) break;
                line = line.trim();
                if (line.equals("undo")) {
                    if (history.size() >= 2) {           // undo your move AND the engine's reply
                        pos = history.get(history.size() - 2);
                        history.subList(history.size() - 2, history.size()).clear();
                    }
                    continue;
                }
                Move m = parseMove(pos, line);
                if (m == null) {
                    System.out.println("Illegal or unrecognised move.");
                    continue;
                }
                history.add(pos);
                pos = makeMove(pos, m);
            } else {
                Move m = engine.think(pos, thinkMs);
                System.out.println("Engine plays " + moveToString(m) + "\n");
                history.add(pos);
                pos = makeMove(pos, m);
            }
        }
    } catch (IOException e) {
        System.err.println("Input error: " + e.getMessage());
    }
}
```

Undo goes back **two** positions: the engine's last move and yours. Otherwise the engine would immediately replay its move.

## 8.3 The UCI protocol

**UCI** (Universal Chess Interface) is a simple text protocol over standard input/output. The GUI writes commands to your program's stdin, and you write answers to stdout. Supporting it lets your engine run in any UCI-compatible GUI, for example:

- **Cute Chess** (free, cross-platform). Its command-line tool `cutechess-cli` is also the standard way to run engine-vs-engine matches.
- **Arena** (free, Windows)
- **Banksia GUI**, **En Croissant**, and many others

> Using a GUI to *test* your engine doesn't make it a dependency. Your engine is still a standalone program using only the Java standard library.

### A typical conversation

`>` = GUI to engine, `<` = engine to GUI:

```
> uci
< id name TutorialEngineJava
< id author You
< uciok
> isready
< readyok
> ucinewgame
> position startpos moves e2e4 e7e5
> go wtime 60000 btime 60000 winc 1000 binc 1000
< info depth 1 score cp 50 nodes 30 time 0 pv g1f3
< info depth 2 score cp 0 nodes 210 time 1 pv g1f3
< ...
< bestmove g1f3
> position startpos moves e2e4 e7e5 g1f3 b8c6
> go wtime 58500 btime 59000 winc 1000 binc 1000
< ...
> quit
```

### The essential commands

| Command | Meaning | Your response |
|---|---|---|
| `uci` | "Are you a UCI engine?" | `id name …`, `id author …`, then `uciok` |
| `isready` | "Are you done setting up?" | `readyok` |
| `ucinewgame` | A new game is starting | Reset internal state (none needed yet) |
| `position startpos moves …` | Set the position: start, then play these moves | Nothing |
| `position fen <fen> moves …` | Same, from a FEN | Nothing |
| `go …` | Start thinking | `info …` lines (optional), then **`bestmove <move>`** |
| `quit` | Exit | Exit |

`go` parameters you should handle:

| Parameter | Meaning |
|---|---|
| `wtime` / `btime` | Milliseconds left on White's / Black's clock |
| `winc` / `binc` | Increment per move, in ms |
| `movestogo` | Moves until the next time control (if any) |
| `movetime` | Think exactly this many ms |
| `depth` | Search to this depth only |

### Two important rules

1. **Flush after every response.** The GUI is waiting on a pipe, and if your output sits in a buffer, it waits forever. Call `System.out.flush()` after `uciok`, `readyok`, `info`, and `bestmove`.
2. **Never print anything else to stdout** in UCI mode, apart from protocol output. Debug text confuses GUIs. Use `System.err` for debugging.

### Time management

Given the remaining time and increment, how long should one move take? A simple, safe formula:

```
timeForMove = timeLeft / movesToGo + increment / 2
```

If the GUI doesn't send `movestogo`, assume about 30 moves remain. Also, **never** use more than the time you have left minus a safety margin, because process and pipe overhead can cost tens of milliseconds.

### The UCI loop

```java
public static void uciLoop() {
    Position pos = new Position();
    loadFen(pos, START_FEN);
    Engine engine = new Engine();
    BufferedReader in = new BufferedReader(new InputStreamReader(System.in));

    try {
        String line;
        while ((line = in.readLine()) != null) {
            line = line.trim();
            if (line.isEmpty()) continue;
            String[] tokens = line.split("\\s+");
            String command = tokens[0];

            if (command.equals("uci")) {
                System.out.println("id name TutorialEngineJava");
                System.out.println("id author You");
                System.out.println("uciok");
                System.out.flush();
            } else if (command.equals("isready")) {
                System.out.println("readyok");
                System.out.flush();
            } else if (command.equals("ucinewgame")) {
                loadFen(pos, START_FEN);
            } else if (command.equals("position") && tokens.length > 1) {
                int i = 1;
                if (tokens[i].equals("startpos")) {
                    loadFen(pos, START_FEN);
                    i++;
                } else if (tokens[i].equals("fen")) {
                    i++;
                    StringBuilder fen = new StringBuilder();
                    while (i < tokens.length && !tokens[i].equals("moves")) {
                        if (!fen.isEmpty()) fen.append(' ');
                        fen.append(tokens[i++]);
                    }
                    loadFen(pos, fen.toString());
                }
                if (i < tokens.length && tokens[i].equals("moves")) {
                    i++;
                    while (i < tokens.length) {
                        Move m = parseMove(pos, tokens[i++]);
                        if (m == null) break;            // illegal move: stop, don't play on from the wrong position
                        pos = makeMove(pos, m);
                    }
                }
            } else if (command.equals("go")) {
                long wtime = -1, btime = -1, winc = 0, binc = 0, movetime = -1;
                int depth = MAX_PLY, movestogo = 30;
                for (int i = 1; i < tokens.length; i++) {
                    String tok = tokens[i];
                    try {
                        if (tok.equals("wtime") && i + 1 < tokens.length)          wtime = Long.parseLong(tokens[++i]);
                        else if (tok.equals("btime") && i + 1 < tokens.length)     btime = Long.parseLong(tokens[++i]);
                        else if (tok.equals("winc") && i + 1 < tokens.length)      winc = Long.parseLong(tokens[++i]);
                        else if (tok.equals("binc") && i + 1 < tokens.length)      binc = Long.parseLong(tokens[++i]);
                        else if (tok.equals("movetime") && i + 1 < tokens.length)  movetime = Long.parseLong(tokens[++i]);
                        else if (tok.equals("depth") && i + 1 < tokens.length)     depth = Integer.parseInt(tokens[++i]);
                        else if (tok.equals("movestogo") && i + 1 < tokens.length) movestogo = Integer.parseInt(tokens[++i]);
                    } catch (NumberFormatException e) {
                        // a malformed number: ignore it rather than crash the engine
                    }
                }

                movestogo = Math.max(1, movestogo);              // "movestogo 0" would divide by zero
                long myTime = (pos.side == WHITE) ? wtime : btime;
                long myInc = (pos.side == WHITE) ? winc : binc;
                long limit;
                if (movetime > 0) limit = movetime;
                else if (myTime > 0) limit = Math.max(10L, Math.min(myTime / movestogo + myInc / 2, myTime - 50));
                else limit = (depth < MAX_PLY) ? 1_000_000_000L : 5000L;   // "go depth N" or bare "go"

                Move best = engine.think(pos, (int) Math.min(limit, 1_000_000_000L), depth);
                String text = best.isNull() ? "0000" : moveToString(best);
                System.out.println("bestmove " + text);
                System.out.flush();
            } else if (command.equals("d")) {
                printBoard(pos);                         // non-standard debug command
            } else if (command.equals("quit")) {
                break;
            }
        }
    } catch (IOException e) {
        System.err.println("Input error: " + e.getMessage());
    }
}
```

Notes:

- **Do not close `System.in`** (don't wrap `BufferedReader(new InputStreamReader(System.in))` in a `try`-with-resources block). Closing it closes `System.in` for the whole JVM, which would break subsequent unit tests.
- **`position` resends the whole game every time.** That's how UCI works: the GUI sends the full move list before each `go`. With copy-make, replaying even 100 moves is instantaneous.
- **Bad input never crashes the engine.** A move in `position … moves` that isn't legal stops the replay (playing the remaining moves from the wrong position would only make things worse), and a malformed number in `go` is ignored. A GUI shouldn't send either, but an engine that dies mid-game forfeits it.
- **`bestmove 0000`** is the UCI "null move", sent if there are no legal moves. A GUI shouldn't ask in that situation, but being defensive costs nothing.
- **`d`** isn't part of UCI, but many engines support it for debugging, and you'll use it constantly.

### Selecting the mode in `Main.java`

GUIs start engines **without arguments** and immediately send `uci`, so UCI is the default in the given `Main.java`:

| Command | Effect |
|---|---|
| `java -cp target/classes chess.Main` | UCI mode (what GUIs use) |
| `java -cp target/classes chess.Main play` | Console game, 3 seconds per engine move |
| `java -cp target/classes chess.Main play 10000` | Console game, 10 seconds per move |
| `java -cp target/classes chess.Main perft 5 "<fen>"` | Perft test |
| `java -cp target/classes chess.Main divide 3 "<fen>"` | Divide, for debugging |
| `java -cp target/classes chess.Main show "<fen>"` | Print a position and its legal moves |

### What about the `stop` command?

The full UCI protocol allows `go infinite` followed later by `stop`. To support that, the search must run on a **separate thread** while the main thread keeps reading input. `Thread` and `volatile boolean stopped` (or `AtomicBoolean`) are part of the Java standard library, so you can add this without any third-party code. It's a good exercise once everything else works. For normal timed games, `movetime` and clock-based limits are all you need.

## ✅ Checkpoint and tests

### Try it by hand

1. **UCI.** Run `mvn compile && java -cp target/classes chess.Main` and type:

   ```
   uci
   isready
   position startpos moves e2e4
   go movetime 1000
   quit
   ```

   You should see `uciok`, `readyok`, some `info` lines, and `bestmove …`.
2. **Play a game:** `java -cp target/classes chess.Main play`, and use `undo` at least once.
3. **Load it into a GUI.** Build the JAR with `mvn package -DskipTests`, then create a tiny launcher script (or configure Cute Chess with command `java` and arguments `-jar /path/to/chess-engine-java-1.0-SNAPSHOT.jar`). Then play against it, or set up an engine-vs-engine match.

### 🧪 Tests: `src/test/java/chess/ch08/UciTest.java`

```bash
mvn test -Dgroups=ch08
```

The `runUci()` helper in this file shows how to test code that reads `System.in` and writes `System.out` without changing it: it temporarily swaps `System.in` for a `ByteArrayInputStream` and wraps the call in `CaptureStdout`.

**Given (5):** parsing a legal move, rejecting illegal moves and garbage, the `uci`/`isready` handshake, `position fen` + `go depth` finding a mate, and `go` with clock times.

**Your TODOs (5):**

| Test | What to check |
|---|---|
| `parseMoveIgnoresCase` | `"G1F3"` parses |
| `parseMovePromotionDefaultsToQueen` | `b7b8` → queen, `b7b8n` → knight |
| `uciStartposWithMoves` | `position startpos moves …` is applied before searching |
| `uciFenPositionWithMoves` | `position fen … moves …` is applied before searching |
| `uciNoLegalMovesGivesNullMove` | `bestmove 0000` in stalemate |

Done when: **0 failures, 0 skipped.** Now run `mvn test`: every chapter so far should be green.

## Exercises

1. **Threaded search with `stop`.** Run `think()` on a worker `Thread`, make `stopped` a `volatile boolean` (or `AtomicBoolean`), and have the input loop set it when `stop` arrives.
2. **UCI options.** Support `setoption name Hash value 64` (you'll want this after Chapter 9's transposition table). Advertise it in the `uci` reply with `option name Hash type spin default 16 min 1 max 1024`. With Chapter 9's table at 21 bytes per entry, 64 MB holds about 3.2 million entries; round *down* to a power of two (2,097,152) so the slot mask still works, which means `TT_SIZE` becomes a field set at runtime instead of a constant.
3. **Standard notation.** Make console mode accept moves like `Nf3`, `exd5` or `O-O`. Hint: generate legal moves, convert each to SAN, and compare. Disambiguation (`Nbd2`) is the fiddly part.

## Further reading

- [UCI on the Chess Programming Wiki](https://www.chessprogramming.org/UCI)
- [The UCI protocol specification](https://www.wbec-ridderkerk.nl/html/UCIProtocol.html)
- [Cute Chess](https://github.com/cutechess/cutechess)
- [Time Management](https://www.chessprogramming.org/Time_Management)

**Next:** [Chapter 9 — Next Steps](../09-next-steps/README.md)
