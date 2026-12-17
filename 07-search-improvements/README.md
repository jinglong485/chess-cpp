# Chapter 7 — Search Improvements

**Goal:** turn the basic alpha-beta from Chapter 6 into a real engine. It will stop making horizon blunders, search much deeper through move ordering, and think for a set amount of *time* instead of a fixed depth.

**Where the code goes:** implement `moveScore`, `orderMoves` and `formatScore` in `src/main/java/chess/Chess.java`, and implement `think`, `negamax` and `quiescence` in `src/main/java/chess/Engine.java`.

This chapter covers four techniques:

1. **Quiescence search**: don't stop searching in the middle of a capture sequence
2. **Move ordering**: search the most promising moves first, so alpha-beta prunes more
3. **Iterative deepening**: search depth 1, then 2, then 3… until time runs out
4. **Check extension**: search a bit deeper when in check

At the end, we put them together in the `Engine` class.

## 7.1 The horizon effect and quiescence search

### The problem

A depth-4 search stops at ply 4 and calls `evaluate()`, *whatever is happening on the board*. Suppose at ply 4 your queen captures a defended pawn. The evaluation sees "+1 pawn!" and stops. It never sees the recapture at ply 5 that loses the queen.

The engine will then *seek out* such positions, because they look great. This is called the **horizon effect**.

### The solution

At depth 0, instead of evaluating immediately, continue searching **captures only** until the position is "quiet" (no captures left that are worth making). This is **quiescence search**.

The key idea is the **stand pat** score. The side to move is never *forced* to capture, because it could make a quiet move instead. So the static evaluation is a **lower bound** on the position's value:

- If `evaluate()` is already ≥ beta → cut off immediately, without even trying captures.
- Otherwise, use it as the starting alpha, and only search captures that might *improve* on it.

```java
private int quiescence(Position pos, int alpha, int beta, int ply) {
    nodes++;
    checkTime();
    if (stopped) return 0;

    int standPat = evaluate(pos);
    if (ply >= MAX_PLY) return standPat;
    if (standPat >= beta) return beta;
    if (standPat > alpha) alpha = standPat;

    List<Move> moves = new ArrayList<>();
    generateMoves(pos, moves, true);         // captures (and promotions) only
    orderMoves(pos, moves);

    for (Move m : moves) {
        Position next = makeMove(pos, m);
        if (inCheck(next, pos.side)) continue;
        int score = -quiescence(next, -beta, -alpha, ply + 1);
        if (stopped) return 0;
        if (score >= beta) return beta;
        if (score > alpha) alpha = score;
    }
    return alpha;
}
```

This is where the `capturesOnly` flag from Chapter 3 pays off. (`nodes`, `checkTime()`, `stopped` and `MAX_PLY` are explained in 7.3 and 7.5.)

Quiescence search always terminates: every capture removes a piece, so capture sequences can't go on forever.

Then in the main search, replace `if (depth == 0) return evaluate(pos);` with:

```java
if (depth <= 0) return quiescence(pos, alpha, beta, ply);
```

This is the **single biggest improvement** in this chapter. The engine stops blundering material at the horizon.

## 7.2 Move ordering

Recall from Chapter 6: alpha-beta prunes best when **good moves come first**. Good ordering can easily mean searching 2–3 plies deeper in the same time.

### MVV-LVA: ordering captures

**Most Valuable Victim, Least Valuable Attacker.** Search captures of big pieces first, and among those, captures made by small pieces first. Pawn takes queen comes very early; queen takes pawn comes later.

```java
public static int moveScore(Position pos, Move m) {
    int attacker = Math.abs(pos.board[m.from()]);
    int victim = Math.abs(pos.board[m.to()]);
    if (attacker == PAWN && m.to() == pos.ep) victim = PAWN;   // en passant

    int score = 0;
    if (victim != EMPTY) score += 10000 + 10 * PIECE_VALUE[victim] - PIECE_VALUE[attacker];
    if (m.promo() != EMPTY) score += 9000 + PIECE_VALUE[m.promo()];
    return score;
}
```

- The `10000` puts every capture ahead of every quiet move.
- `10 * victim` dominates, so victim value matters most, and `- attacker` breaks ties.
- Promotions come right after captures, with queen promotions first.
- Quiet moves score 0, and their order is unchanged.

### Sorting

```java
public static void orderMoves(Position pos, List<Move> moves) {
    record ScoredMove(int score, Move move) {}
    List<ScoredMove> scored = new ArrayList<>(moves.size());
    for (Move m : moves) scored.add(new ScoredMove(moveScore(pos, m), m));
    scored.sort((a, b) -> Integer.compare(b.score(), a.score()));
    for (int i = 0; i < moves.size(); i++) moves.set(i, scored.get(i).move());
}
```

Java's `List.sort` (TimSort) is **stable**, so moves with equal scores keep their generation order. That makes the engine deterministic, which helps a lot when debugging. Notice also that we compute `moveScore` once per move instead of on every comparison.

> **Performance note:** sorting the whole list is wasteful when a cutoff often happens on the first move. Real engines use *selection*: on each step, swap the best remaining move to the front. Try it as an exercise once everything works.

Chapter 9 adds two more ordering ideas for quiet moves (killer moves and the hash move), which help a lot.

## 7.3 Iterative deepening and time control

### Why not just search depth 6?

Because you don't know how long depth 6 will take. It might be 0.1 seconds in an endgame or a minute in a complicated middlegame. Real games are played on a clock.

### Iterative deepening

Search depth 1. Then depth 2. Then depth 3. Keep going until time runs out, and play the best move from the **last completed** depth.

This sounds wasteful, but it isn't:

- Each depth costs several times more than the previous one, so the earlier iterations are a small fraction of the total.
- Searching the **previous iteration's best move first** gives excellent move ordering at the root, so the deeper search is often *faster* than it would be on its own.
- You always have a ready answer.

### Stopping cleanly

Checking the clock is relatively slow, so check every 2,048 nodes:

```java
private void checkTime() {
    if ((nodes & 2047) == 0 && elapsedMs() >= timeLimitMs) {
        stopped = true;
    }
}
```

`(nodes & 2047) == 0` is true once every 2,048 nodes; it's a cheap way to write `nodes % 2048 == 0`. `elapsedMs()` uses `System.nanoTime()` (a monotonic clock, unlike `System.currentTimeMillis()`).

When `stopped` becomes true, every search method returns immediately (`if (stopped) return 0;`). The score returned is garbage, so the root must **throw away the unfinished iteration** and keep the best move from the previous one.

## 7.4 Check extension

When the side to move is in check, increase the depth by one:

```java
boolean check = inCheck(pos, pos.side);
if (check) depth++;
```

Why it helps:

- Positions in check have few legal moves, so the extension is cheap.
- Checks are often part of forcing tactics such as mating attacks, so seeing one ply further finds them.
- It means a position in check never drops straight into quiescence search, which doesn't handle check (it only looks at captures, and the right answer to a check might be a quiet block). This is how the engine finds checkmates reliably.

## 7.5 Putting it all together: the Engine class

Now that the search has state (timer, node counter, stop flag), a class is the natural home for it. `Engine.java` already gives you the fields, overloads, `elapsedMs()` and `checkTime()`:

> 📌 *Already in `src/main/java/chess/Engine.java`. Shown here for reference.*

```java
public class Engine {
    private long startTimeNanos;
    private long timeLimitMs = 0;
    private boolean stopped = false;
    private long nodes = 0;

    public Move think(Position root, int timeLimitMs) { ... }
    public Move think(Position root, int timeLimitMs, int maxDepth) { ... }
    public Move think(Position root, int timeLimitMs, int maxDepth, List<Long> gameHistory) { ... }

    private long elapsedMs() {
        return (System.nanoTime() - startTimeNanos) / 1_000_000L;
    }
    private void checkTime() {
        if ((nodes & 2047) == 0 && elapsedMs() >= timeLimitMs) stopped = true;
    }
    private int quiescence(Position pos, int alpha, int beta, int ply) { ... }
    private int negamax(Position pos, int depth, int alpha, int beta, int ply) { ... }
}
```

`MAX_PLY` (64) caps recursion depth. Check extensions and long capture chains could otherwise, in rare cases, recurse very deeply.

### The main search

This is Chapter 6's `alphaBeta`, plus check extension, quiescence, ordering and the stop flag:

```java
private int negamax(Position pos, int depth, int alpha, int beta, int ply) {
    if (pos.halfmove >= 100) return 0;

    boolean check = inCheck(pos, pos.side);
    if (check) depth++;                              // check extension
    if (depth <= 0) return quiescence(pos, alpha, beta, ply);
    if (ply >= MAX_PLY) return evaluate(pos);

    nodes++;
    checkTime();
    if (stopped) return 0;

    List<Move> moves = new ArrayList<>();
    generateMoves(pos, moves);
    orderMoves(pos, moves);

    int legal = 0;
    for (Move m : moves) {
        Position next = makeMove(pos, m);
        if (inCheck(next, pos.side)) continue;
        legal++;
        int score = -negamax(next, depth - 1, -beta, -alpha, ply + 1);
        if (stopped) return 0;
        if (score >= beta) return beta;
        if (score > alpha) alpha = score;
    }

    if (legal == 0) return check ? -MATE + ply : 0;
    return alpha;
}
```

### The iterative-deepening driver

Put `formatScore` in `Chess.java` and `think` in `Engine.java` (import `static chess.Chess.*;`):

```java
// in Chess.java
public static String formatScore(int score) {
    if (score >= MATE - MAX_PLY) return "mate " + ((MATE - score + 1) / 2);
    if (score <= -MATE + MAX_PLY) return "mate -" + ((MATE + score) / 2);
    return "cp " + score;
}
```

```java
// in Engine.java
public Move think(Position root, int timeLimitMs, int maxDepth, List<Long> gameHistory) {
    this.startTimeNanos = System.nanoTime();
    this.timeLimitMs = timeLimitMs;
    this.stopped = false;
    this.nodes = 0;

    List<Move> moves = new ArrayList<>(legalMoves(root));
    if (moves.isEmpty()) return Move.NULL_MOVE;
    orderMoves(root, moves);
    Move best = moves.get(0);

    for (int depth = 1; depth <= maxDepth; depth++) {
        int alpha = -INF, beta = INF;
        int bestScore = -INF;
        Move iterationBest = moves.get(0);

        for (Move m : moves) {
            int score = -negamax(makeMove(root, m), depth - 1, -beta, -alpha, 1);
            if (stopped) break;
            if (score > bestScore) {
                bestScore = score;
                iterationBest = m;
            }
            if (score > alpha) alpha = score;
        }
        if (stopped) break;                         // unfinished iteration: ignore it

        best = iterationBest;
        int idx = moves.indexOf(best);
        if (idx > 0) {
            moves.remove(idx);
            moves.add(0, best);                     // search the best move first next time
        }

        System.out.println("info depth " + depth
                + " score " + formatScore(bestScore)
                + " nodes " + nodes
                + " time " + elapsedMs()
                + " pv " + moveToString(best));
        System.out.flush();

        if (Math.abs(bestScore) >= MATE - MAX_PLY) break;   // found a forced mate
        if (elapsedMs() * 2 > this.timeLimitMs) break;      // next depth won't finish
    }
    return best;
}
```

Points worth understanding:

- **`gameHistory`** is ignored for now. Chapter 9 uses it for repetition detection.
- **`moves.indexOf(best)`** works out of the box because `Move` is a Java `record` (which implements `.equals()` by comparing `from`, `to`, and `promo`). Moving `best` to index `0` puts it first on the next iteration without scrambling the rest.
- **`formatScore`** converts mate scores into "mate in N moves". A score of `MATE − p` means mate at ply *p*. Mate in *N* full moves is `(p + 1) / 2`. Negative means *we* are getting mated.
- **Early exit on mate:** if we've found a forced mate, searching deeper won't find a better one.
- **The "half time" rule:** each depth usually takes several times longer than the previous one. If we've used more than half the budget, the next iteration almost certainly won't finish, so we stop now rather than waste the time.
- **The `info` line** uses the UCI output format (Chapter 8), so chess GUIs can display it directly.

## ✅ Checkpoint and tests

### See it think

There's no command-line way to run a search until Chapter 8's UCI loop exists. Once it does, you can watch the engine think:

```bash
printf 'position startpos moves e2e4 e7e5 g1f3\ngo movetime 3000\nquit\n' | java -cp target/classes chess.Main
```

Typical `info` output from this tutorial's engine (3 seconds):

```
info depth 1 score cp 0 nodes 48 time 0 pv b8c6
info depth 2 score cp -50 nodes 172 time 0 pv b8c6
info depth 3 score cp 0 nodes 2030 time 2 pv b8c6
info depth 4 score cp -40 nodes 18090 time 12 pv b8c6
info depth 5 score cp 0 nodes 122356 time 65 pv b8c6
info depth 6 score cp -30 nodes 919217 time 540 pv b8c6
```

Notice the scores alternate up and down between odd and even depths. That's normal (the "odd-even effect"): at odd depths the side to move gets the last move, which flatters it slightly.

### 🧪 Tests: `src/test/java/chess/ch07/SearchTest.java`

```bash
mvn test -Dgroups=ch07
```

Search tests use a **fixed depth** with a huge time limit, so the result is the same on every machine. `SearchTest` provides `bestMove(fen, depth)`, which also captures the `info` lines into `output` so tests can check the score.

**Given (7):** mate in 1 (two positions, parameterized), mate in 2 (checked by score, since several moves mate), capturing a hanging queen, **quiescence** (at depth 1, the engine must not grab a defended pawn with its queen), MVV-LVA scores, and `orderMoves` putting the best capture first.

**Your TODOs (5, plus one case to add):**

| Test | What to check |
|---|---|
| `mateInOnePositions` values | Add the fool's mate, where *Black* mates |
| `seesItIsGettingMated` | The score says `mate -1` |
| `returnsNullMoveWhenThereAreNoLegalMoves` | `from() == to()` (`m.isNull()`) in stalemate |
| `returnsALegalMove` | The result is always a legal move |
| `respectsTheTimeLimit` | A 200 ms search finishes well within 1 second |
| `mateScoresFormatScore` | `cp`, `mate N` and `mate -N` formatting |

Done when: **0 failures, 0 skipped.** Also try removing the quiescence call and confirm the quiescence test goes red.

## Exercises

1. **Measure ordering.** Count nodes to depth 5 from a middlegame position with `orderMoves` enabled and disabled. Expect a big difference.
2. **Selection instead of sorting.** Replace the full sort with "pick the best remaining move" inside the loop. Measure the speed.
3. **Delta pruning.** In quiescence, skip a capture if `standPat + value of captured piece + 200 < alpha`. Even winning that piece can't raise the score to alpha.
4. **Better time management.** Allocate more time when the best move changes between iterations (the engine is "unsure"), and less when it has stayed the same for several iterations.

## Further reading

- [Quiescence Search](https://www.chessprogramming.org/Quiescence_Search)
- [Move Ordering](https://www.chessprogramming.org/Move_Ordering)
- [MVV-LVA](https://www.chessprogramming.org/MVV-LVA)
- [Iterative Deepening](https://www.chessprogramming.org/Iterative_Deepening)
- [Check Extensions](https://www.chessprogramming.org/Check_Extensions)

**Next:** [Chapter 8 — Console Play & the UCI Protocol](../08-interfaces/README.md)
