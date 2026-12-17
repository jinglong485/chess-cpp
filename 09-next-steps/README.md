# Chapter 9 — Next Steps: Hashing, Transposition Tables & Pruning

You now have a complete, working engine. This chapter covers the techniques that take it from "decent" to "strong", roughly in the order you should add them:

1. **Zobrist hashing**: a fingerprint for every position
2. **Repetition detection**: understand draws by repetition
3. **Transposition table**: remember positions you've already searched
4. **Killer moves**: better ordering for quiet moves
5. **Null-move pruning**: skip hopeless branches early
6. **PVS and late move reductions**: search unlikely moves less deeply
7. Beyond: bitboards, testing methodology, and neural network evaluation

> **Results from this series:** with items 1–6 added, the same engine typically jumps from **depth 6 to depth 9–10** in 3 seconds, and wins engine-vs-engine matches against the Chapter 8 version decisively.

**Where the code goes:** `initZobrist` and `computeHash` are already stubbed in `src/main/java/chess/Chess.java`. You'll implement them there, and you'll extend `src/main/java/chess/Engine.java` with the transposition table, repetition history, killer moves, and pruning (section 9.3 shows the full class layout).

**Add one feature at a time, and test after each one.** These techniques interact, and a bug in one can be hidden by another.

## 9.1 Zobrist hashing

Many features below need to answer "have I seen this position before?" quickly. Comparing whole boards is too slow, so we compute a 64-bit **hash** (`long`) for each position.

**Zobrist hashing** assigns a random 64-bit number to every (piece, square) pair, plus numbers for the side to move, the castling rights and the en passant file. A position's hash is the **XOR** of the numbers for everything present in it.

Why XOR? Because it's its own inverse: `h ^ x ^ x == h`. That means you can later update a hash **incrementally** when a piece moves: XOR it out of the old square and into the new one.

You need random numbers, with a fixed seed so keys are identical on every run (keeping the engine deterministic). **SplitMix64** is a tiny, high-quality generator:

```java
private static final long[][] ZOBRIST_PIECE = new long[13][64];  // [piece + 6][square]
private static long ZOBRIST_SIDE;
private static final long[] ZOBRIST_CASTLING = new long[16];
private static final long[] ZOBRIST_EP_FILE = new long[8];

private static long splitmix64(long[] state) {
    long z = (state[0] += 0x9E3779B97F4A7C15L);
    z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
    z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
    return z ^ (z >>> 31);
}

public static void initZobrist() {
    long[] seed = {2026L};
    for (int p = 0; p < 13; p++) {
        for (int sq = 0; sq < 64; sq++) {
            ZOBRIST_PIECE[p][sq] = splitmix64(seed);
        }
    }
    ZOBRIST_SIDE = splitmix64(seed);
    for (int i = 0; i < 16; i++) ZOBRIST_CASTLING[i] = splitmix64(seed);
    for (int i = 0; i < 8; i++) ZOBRIST_EP_FILE[i] = splitmix64(seed);
}

public static long computeHash(Position pos) {
    long h = 0;
    for (int sq = 0; sq < 64; sq++) {
        if (pos.board[sq] != EMPTY) h ^= ZOBRIST_PIECE[pos.board[sq] + 6][sq];
    }
    if (pos.side == BLACK) h ^= ZOBRIST_SIDE;
    h ^= ZOBRIST_CASTLING[pos.castling];
    if (pos.ep != -1) h ^= ZOBRIST_EP_FILE[fileOf(pos.ep)];
    return h;
}
```

> **Java tip: `>>>` vs `>>`.** Java's `long` is signed, so `+`, `*`, and `^` produce the exact same 64 bits as unsigned arithmetic, **except** right shift: `>>` sign-extends negative numbers, whereas `>>>` is the unsigned logical shift that SplitMix64 expects. Always use `>>>` for bit-mixing and bitboards in Java.

Call `initZobrist()` before computing any hash. The given `Main.java` already calls it at startup, and the `Engine` constructor will too (see 9.3). The seed is fixed, so calling it more than once always produces the same keys and is harmless.

This version recomputes the hash from scratch, which is simple and correct. As an exercise, store the hash in `Position` and update it incrementally in `makeMove`. Then verify it with `assert next.hash == computeHash(next);` (run with `java -ea`) while running perft.

## 9.2 Repetition detection

If the same position occurs three times, the game is a draw. The engine needs to know this for two reasons:

- To **avoid** repetition when it's winning. Otherwise it may shuffle pieces back and forth forever.
- To **seek** repetition (for example, perpetual check) when it's losing.

Inside the search, engines treat even a **single** repetition as a draw. If repeating a position was good, the opponent could just repeat it again, so the score of the cycle is effectively 0.

Keep a list of the hashes of all earlier positions: the game history from the GUI, plus the current search path. Only positions since the last capture or pawn move can repeat (that's what `halfmove` counts), and only positions with the *same side to move*, which means every second entry:

```java
// inside Engine
private final List<Long> history = new ArrayList<>();   // hashes of earlier positions (game + search path)

private boolean isRepetition(long hash, int halfmove) {
    int n = history.size();
    for (int i = n - 2; i >= 0 && i >= n - halfmove; i -= 2) {
        if (history.get(i) == hash) return true;
    }
    return false;
}
```

In `negamax`, check this at the top, push the hash before searching children, and pop it afterwards:

```java
long hash = computeHash(pos);
if (ply > 0 && (pos.halfmove >= 100 || isRepetition(hash, pos.halfmove))) return 0;
// ...
history.add(hash);
for (/* each move */) { /* ... */ }
history.remove(history.size() - 1);
```

`think()` needs the game's history. Its `gameHistory` parameter has been there since Chapter 7, unused; now at the start of `think()`:

```java
history.clear();
history.addAll(gameHistory);
```

And inside `think()`, compute `long rootHash = computeHash(root);`, push `history.add(rootHash);` before searching each iteration's moves, and `history.remove(history.size() - 1);` afterwards!

In `uciLoop()`, keep a `List<Long> gameHistory = new ArrayList<>();`, clear it on `position`/`ucinewgame`, add `computeHash(pos)` before applying each move from `position … moves …`, and pass `gameHistory` to `engine.think(pos, limit, depth, gameHistory)`.

## 9.3 The transposition table (TT)

Different move orders often reach the same position. For example, `1.Nf3 Nf6 2.Nc3` and `1.Nc3 Nf6 2.Nf3` both lead to the same place. These are **transpositions**. Iterative deepening also re-searches the same positions at every depth. A **transposition table** remembers results so they can be reused.

### What to store

Each entry needs five things: the full hash (to tell apart two positions that land in the same slot), the depth searched, the score, what kind of score it is (see below), and the best move found.

The obvious Java design is an array of small `TTEntry` objects. Avoid it: a million objects cost about 45 MB, because every object carries a header and a reference, and creating them takes 40–60 ms every time you construct an `Engine`. Instead, keep **one array of primitives per field**. Entry number `slot` is `ttKey[slot]`, `ttDepth[slot]`, and so on:

```java
private static final int TT_SIZE = 1 << 20;                          // ~1 million entries; must be a power of two
private static final int TT_EXACT = 1, TT_LOWER = 2, TT_UPPER = 3;   // 0 means "empty slot"

private final long[] ttKey   = new long[TT_SIZE];   // full hash, to detect collisions
private final int[]  ttDepth = new int[TT_SIZE];    // how deep this result was searched
private final int[]  ttScore = new int[TT_SIZE];
private final byte[] ttFlag  = new byte[TT_SIZE];   // what kind of score it is (see below)
private final int[]  ttBest  = new int[TT_SIZE];    // best move, packed into an int; 0 = none
```

That's 21 bytes per entry, about 21 MB in all, and Java hands each array over already filled with zeros, so there is nothing to initialize and nothing can be `null`. Numbering the flags from 1 means an empty slot (flag 0) can never produce a cutoff, even in the astronomically unlikely case that a real position hashes to 0.

A `Move` is three small numbers, so it packs into one `int`: 6 bits for each square, and the promotion piece above them. No real move goes from a1 to a1, so `0` can safely mean "no move":

```java
private static int packMove(Move m) {
    return (m == null) ? 0 : m.from() | (m.to() << 6) | (m.promo() << 12);
}

private static Move unpackMove(int packed) {
    return (packed == 0) ? null : new Move(packed & 63, (packed >>> 6) & 63, packed >>> 12);
}
```

Because `Move` is a record, the unpacked move `equals()` the matching move in the move list, which is all the move ordering needs.

### Clearing the table between games

Entries left over from another game are harmless but useless, so a new game should start with an empty table:

```java
public void clearTable() {
    Arrays.fill(ttKey, 0L);
    Arrays.fill(ttDepth, 0);
    Arrays.fill(ttScore, 0);
    Arrays.fill(ttFlag, (byte) 0);
    Arrays.fill(ttBest, 0);
}
```

In `uciLoop()`, call it when the GUI announces a new game:

```java
} else if (command.equals("ucinewgame")) {
    loadFen(pos, START_FEN);
    gameHistory.clear();
    engine.clearTable();
```

Don't clear it between moves of the same game: what the engine learned while thinking about the last move is exactly what makes the next search fast.

By the end of this chapter, the `Engine` class in `Engine.java` has this structure:

```java
public class Engine {
    private static final int TT_SIZE = 1 << 20;
    private static final int TT_EXACT = 1, TT_LOWER = 2, TT_UPPER = 3;

    private long startTimeNanos;
    private long timeLimitMs = 0;
    private boolean stopped = false;
    private long nodes = 0;
    private final long[] ttKey   = new long[TT_SIZE];
    private final int[]  ttDepth = new int[TT_SIZE];
    private final int[]  ttScore = new int[TT_SIZE];
    private final byte[] ttFlag  = new byte[TT_SIZE];
    private final int[]  ttBest  = new int[TT_SIZE];
    private final List<Long> history = new ArrayList<>();
    private final Move[][] killers = new Move[MAX_PLY + 1][2];

    public Engine() {
        initZobrist();
    }

    // think(...) overloads, elapsedMs(), checkTime(), clearTable(), packMove(...), unpackMove(...),
    // isRepetition(...), orderMoves(pos, moves, ttMove, ply), quiescence(...), negamax(...)
}
```

Keep `Chess.orderMoves(pos, moves)` from Chapter 7: its test still uses it, and `Engine`'s private `orderMoves` calls `Chess.moveScore` just like it does.

> **Watch out: one call in `think()` must change.** In Java, a method declared in a class *hides* every statically imported method with the same name, whatever its parameters. Once `Engine` has its own `orderMoves(pos, moves, ttMove, ply)`, the Chapter 7 line `orderMoves(root, moves);` in `think()` stops compiling ("method orderMoves in class Engine cannot be applied to given types"). Write the class name explicitly:
>
> ```java
> Chess.orderMoves(root, moves);
> ```
>
> The `orderMoves(pos, moves)` call in `quiescence` has the same problem; section 9.7 changes it to `orderMoves(pos, moves, null, ply)`.

The slot for a position is `(int) (hash & (TT_SIZE - 1))`, the low 20 bits of the hash. That's why the size is a power of two—and in Java, masking with `TT_SIZE - 1` guarantees a **non-negative** index, unlike `hash % TT_SIZE` which can be negative for negative `long` hashes!

### The three kinds of score

Because of alpha-beta, a search result isn't always an exact value:

| Search outcome | What we know | Flag |
|---|---|---|
| Score landed between alpha and beta | The exact value | `TT_EXACT` |
| Beta cutoff (score ≥ beta) | The true value is **at least** this | `TT_LOWER` (lower bound) |
| No move raised alpha | The true value is **at most** this | `TT_UPPER` (upper bound) |

When probing, a stored result is only usable if it was searched **at least as deep** as we need now, and its bound actually settles the question:

```java
int slot = (int) (hash & (TT_SIZE - 1));
Move ttMove = null;
if (ttKey[slot] == hash) {
    ttMove = unpackMove(ttBest[slot]);                // useful for ordering even if too shallow
    if (ply > 0 && ttDepth[slot] >= depth) {
        int s = scoreFromTT(ttScore[slot], ply);
        if (ttFlag[slot] == TT_EXACT) return s;
        if (ttFlag[slot] == TT_LOWER && s >= beta) return beta;
        if (ttFlag[slot] == TT_UPPER && s <= alpha) return alpha;
    }
}
```

We skip the cutoff at the root (`ply > 0`), because the root must always return a real move.

**Check the flag every time.** Returning the stored score whenever the depth is good enough, whatever its flag, is a tempting shortcut and a disastrous one: a bound is not a score. An engine with that bug announces mates that don't exist. The test `neverReportsAMateThatIsNotThere` catches it.

### Mate scores need adjusting

Mate scores depend on `ply`: "mate in 3 plies *from the root*". But the TT stores positions *independent* of where they were found. So convert to "mate in N plies *from this position*" when storing, and convert back when loading:

```java
private static int scoreToTT(int score, int ply) {
    if (score >= MATE - MAX_PLY) return score + ply;
    if (score <= -MATE + MAX_PLY) return score - ply;
    return score;
}

private static int scoreFromTT(int score, int ply) {
    if (score >= MATE - MAX_PLY) return score - ply;
    if (score <= -MATE + MAX_PLY) return score + ply;
    return score;
}
```

Forgetting this is a classic bug: the engine announces mates that don't exist, or misses real ones.

### Storing, at the end of negamax

```java
int flag = (alpha >= beta) ? TT_LOWER : (alpha > originalAlpha ? TT_EXACT : TT_UPPER);
ttKey[slot] = hash;
ttDepth[slot] = depth;
ttScore[slot] = scoreToTT(alpha, ply);
ttFlag[slot] = (byte) flag;
ttBest[slot] = packMove(bestMove);
```

`originalAlpha` is the alpha value at the start of the method. Save it before the move loop. `slot` is the one computed for the probe. **Never store a result if `stopped` is true**, because the score is garbage.

### The hash move

Even when the stored depth is too shallow for a cutoff, the stored best move is very often the best move in this position. **Search it first.** This is one of the most effective move-ordering techniques there is.

## 9.4 Killer moves

MVV-LVA orders captures, but most moves are quiet. **Killer moves** are quiet moves that caused a beta cutoff at the same ply in a sibling branch. A move that refuted one line often refutes similar lines too.

Keep two killers per ply:

```java
private final Move[][] killers = new Move[MAX_PLY + 1][2];

// on a beta cutoff by a quiet move:
if (quiet && !m.equals(killers[ply][0])) {
    killers[ply][1] = killers[ply][0];
    killers[ply][0] = m;
}
```

Then ordering becomes: **hash move**, then captures (MVV-LVA), then killers, then the other quiet moves:

```java
private void orderMoves(Position pos, List<Move> moves, Move ttMove, int ply) {
    record ScoredMove(int score, Move move) {}
    List<ScoredMove> scored = new ArrayList<>(moves.size());
    for (Move m : moves) {
        int s = moveScore(pos, m);
        if (m.equals(ttMove)) s = 1_000_000;
        else if (s == 0 && m.equals(killers[ply][0])) s = 8000;
        else if (s == 0 && m.equals(killers[ply][1])) s = 7000;
        scored.add(new ScoredMove(s, m));
    }
    scored.sort((a, b) -> Integer.compare(b.score(), a.score()));
    for (int i = 0; i < moves.size(); i++) moves.set(i, scored.get(i).move());
}
```

Clear the killers at the start of each `think()` (`for (Move[] row : killers) Arrays.fill(row, null);`). The next step after killers is the **history heuristic**: a `[piece][to-square]` table that rewards quiet moves every time they cause a cutoff, anywhere in the tree.

## 9.5 Null-move pruning

The idea: if I could **pass** (make no move at all) and my position would *still* be so good that the opponent can't get below beta, then a real move will almost certainly do even better. So we can cut this branch off after a cheap, *reduced-depth* search.

```java
private static boolean hasNonPawnMaterial(Position pos, int color) {
    for (int sq = 0; sq < 64; sq++) {
        int piece = pos.board[sq] * color;
        if (piece > PAWN && piece < KING) return true;
    }
    return false;
}

private static Position makeNullMove(Position pos) {
    Position next = pos.copy();
    next.side = -pos.side;
    next.ep = -1;
    next.halfmove = pos.halfmove + 1;
    return next;
}

// inside negamax, after the TT probe:
if (!check && ply > 0 && depth >= 3 && hasNonPawnMaterial(pos, pos.side)) {
    final int R = 2;                                         // depth reduction
    history.add(hash);
    int score = -negamax(makeNullMove(pos), depth - 1 - R, -beta, -beta + 1, ply + 1);
    history.remove(history.size() - 1);
    if (stopped) return 0;
    if (score >= beta) return beta;
}
```

The conditions matter:

- **Not in check.** "Passing" while in check would be illegal: the opponent could simply take the king. Forget this condition and the engine misses mates in which the defender is in check, because the defender "passes" its way out. The test `findsAProvenMateAtItsTrueDistance` catches it.
- **Has pieces other than pawns.** In pawn endgames, *zugzwang* is common: positions where any move makes things worse, so passing would be better than every legal move. That breaks the assumption behind this technique.
- **`-beta, -beta + 1`** is a *null window*. We only need a yes/no answer ("is the score ≥ beta?"), and a zero-width window answers that very cheaply.

## 9.6 Principal Variation Search and Late Move Reductions

With good move ordering, the **first** move is usually the best. So:

- **PVS:** search the first move with the full window. Search every later move with a cheap null window, `(alpha, alpha + 1)`, just to *prove* it's no better. In the rare case that it is better, re-search it with the full window.
- **LMR:** moves late in the ordered list (quiet moves after the first few) are very unlikely to be best, so search them **one ply shallower**. If one surprises us, re-search it at full depth.

```java
boolean quiet = moveScore(pos, m) == 0;
int score;
if (legal == 1) {
    score = -negamax(next, depth - 1, -beta, -alpha, ply + 1);               // full window
} else {
    int reduction = (depth >= 3 && legal > 4 && quiet && !check && !inCheck(next, next.side)) ? 1 : 0;
    score = -negamax(next, depth - 1 - reduction, -alpha - 1, -alpha, ply + 1);  // null window
    if (score > alpha && reduction > 0) {
        score = -negamax(next, depth - 1, -alpha - 1, -alpha, ply + 1);      // undo the reduction
    }
    if (score > alpha && score < beta) {
        score = -negamax(next, depth - 1, -beta, -alpha, ply + 1);           // full re-search
    }
}
```

We never reduce captures, promotions, moves made while in check, or moves that give check. Those are exactly the moves that can change everything.

Strong engines use a reduction that grows with depth and move number, often from a table based on `Math.log(depth) * Math.log(moveNumber)`. A flat reduction of 1 is a safe start.

## 9.7 The full negamax with everything

Here's how all the pieces fit together. Since the method now pushes onto `history`, it can't simply `return beta` in the middle of the loop. It must `break`, so removing the hash from `history` always runs:

```java
private int negamax(Position pos, int depth, int alpha, int beta, int ply) {
    long hash = computeHash(pos);
    if (ply > 0 && (pos.halfmove >= 100 || isRepetition(hash, pos.halfmove))) return 0;

    boolean check = inCheck(pos, pos.side);
    if (check) depth++;
    if (depth <= 0) return quiescence(pos, alpha, beta, ply);
    if (ply >= MAX_PLY) return evaluate(pos);

    nodes++;
    checkTime();
    if (stopped) return 0;

    // Transposition table probe
    int slot = (int) (hash & (TT_SIZE - 1));
    Move ttMove = null;
    if (ttKey[slot] == hash) {
        ttMove = unpackMove(ttBest[slot]);
        if (ply > 0 && ttDepth[slot] >= depth) {
            int s = scoreFromTT(ttScore[slot], ply);
            if (ttFlag[slot] == TT_EXACT) return s;
            if (ttFlag[slot] == TT_LOWER && s >= beta) return beta;
            if (ttFlag[slot] == TT_UPPER && s <= alpha) return alpha;
        }
    }

    // Null-move pruning
    if (!check && ply > 0 && depth >= 3 && hasNonPawnMaterial(pos, pos.side)) {
        final int R = 2;
        history.add(hash);
        int score = -negamax(makeNullMove(pos), depth - 1 - R, -beta, -beta + 1, ply + 1);
        history.remove(history.size() - 1);
        if (stopped) return 0;
        if (score >= beta) return beta;
    }

    List<Move> moves = new ArrayList<>();
    generateMoves(pos, moves);
    orderMoves(pos, moves, ttMove, ply);

    int originalAlpha = alpha;
    Move bestMove = null;
    int legal = 0;
    history.add(hash);

    for (Move m : moves) {
        Position next = makeMove(pos, m);
        if (inCheck(next, pos.side)) continue;
        legal++;

        boolean quiet = moveScore(pos, m) == 0;
        int score;
        if (legal == 1) {
            score = -negamax(next, depth - 1, -beta, -alpha, ply + 1);
        } else {
            int reduction = (depth >= 3 && legal > 4 && quiet && !check && !inCheck(next, next.side)) ? 1 : 0;
            score = -negamax(next, depth - 1 - reduction, -alpha - 1, -alpha, ply + 1);
            if (score > alpha && reduction > 0) {
                score = -negamax(next, depth - 1, -alpha - 1, -alpha, ply + 1);
            }
            if (score > alpha && score < beta) {
                score = -negamax(next, depth - 1, -beta, -alpha, ply + 1);
            }
        }
        if (stopped) break;

        if (score >= beta) {
            if (quiet && !m.equals(killers[ply][0])) {
                killers[ply][1] = killers[ply][0];
                killers[ply][0] = m;
            }
            alpha = beta;
            bestMove = m;
            break;
        }
        if (score > alpha) {
            alpha = score;
            bestMove = m;
        }
    }
    history.remove(history.size() - 1);
    if (stopped) return 0;

    if (legal == 0) return check ? -MATE + ply : 0;

    int flag = (alpha >= beta) ? TT_LOWER : (alpha > originalAlpha ? TT_EXACT : TT_UPPER);
    ttKey[slot] = hash;
    ttDepth[slot] = depth;
    ttScore[slot] = scoreToTT(alpha, ply);
    ttFlag[slot] = (byte) flag;
    ttBest[slot] = packMove(bestMove);
    return alpha;
}
```

In `quiescence`, call `orderMoves(pos, moves, null, ply)`. Passing `null` disables the hash-move bonus cleanly (and since quiescence only searches captures/promotions where `moveScore > 0`, killers are skipped automatically).

## 9.8 Measuring improvements properly

**"It feels stronger" is not evidence.** Every serious engine developer tests changes the same way: play many games between the new version and the old version, and look at the result statistically.

- **Tool:** `cutechess-cli` (part of Cute Chess) runs engine-vs-engine matches from the command line.
- **Openings:** use a varied set of starting positions, and play each one twice with colors swapped. Otherwise both engines play the same game over and over.
- **Time control:** fast games (for example, 10 seconds + 0.1 second increment) let you play hundreds of games quickly.
- **How many games?** Many more than you'd think. Detecting a 10 Elo improvement reliably takes thousands of games. Look up **SPRT** (Sequential Probability Ratio Test), which stops a test as soon as the result is statistically clear. `cutechess-cli` supports it directly.

Example (the exact flags are documented in `cutechess-cli`'s help):

```bash
cutechess-cli \
  -engine cmd=java arg="-jar chess-new.jar" name=new \
  -engine cmd=java arg="-jar chess-old.jar" name=old \
  -each proto=uci tc=10+0.1 \
  -openings file=openings.epd format=epd order=random \
  -games 2 -rounds 500 -repeat \
  -sprt elo0=0 elo1=10 alpha=0.05 beta=0.05 \
  -concurrency 4
```

## 9.9 Bigger directions

### Bitboards

Represent the board as twelve 64-bit `long`s, one per piece type and color, where bit *n* is set if that piece is on square *n*. Then, for example, "all squares attacked by white pawns" is two shifts and an OR, computed for all pawns at once. Slider attacks use precomputed tables (*magic bitboards*). Moving to bitboards typically makes move generation several times faster. Your perft suite from Chapter 4 lets you check the rewrite against the same numbers.

Java's `Long.bitCount(bb)` and `Long.numberOfTrailingZeros(bb)` compile directly to single CPU instructions (`POPCNT` / `TZCNT`) on modern JVMs, making bitboard loops very fast in Java too.

### Better evaluation

- **Tapered evaluation** (Chapter 5, exercise 2)
- **Pawn structure:** passed, isolated, doubled and backward pawns
- **King safety:** attackers near the king, pawn shield, open files
- **Tuning:** instead of guessing the numbers, fit them automatically to millions of positions from real games. Look up **Texel tuning**.

### NNUE

Modern top engines such as Stockfish replaced the hand-written evaluation with a small neural network (**NNUE**: "Efficiently Updatable Neural Network") that runs fast on a normal CPU. You can implement inference in plain Java with no libraries (and even accelerate it with the JVM's Vector API), and train your own network from your engine's self-play games. It's a big but very rewarding project. Do it last, once the search is solid.

## ✅ Checkpoint and tests

### 🧪 Tests: `src/test/java/chess/ch09/HashingTest.java`

```bash
mvn test -Dgroups=ch09
```

**Given (8):** the same position gives the same hash, **transpositions give the same hash** (the whole point of hashing), no collisions among all 8,902 positions after three plies, and **repetition is scored as a draw**: in a position where Black is about to be mated, the score must become `cp 0` if the position after Black's only move already occurred in the game.

Two more given tests check that the table and pruning **never change the truth**. Speed-ups may make the search faster, never wrong:

- `findsAProvenMateAtItsTrueDistance` (2 positions): forced mates in 3 and in 4, proven by exhaustive search. At depth 5 the engine must report exactly `mate 3` and `mate 4`. A null move tried in check hides these mates; a table that ignores its flags reports the wrong distance.
- `neverReportsAMateThatIsNotThere` (2 positions): White is better but has no mate in 2. The test first proves that with Chapter 6's `alphaBeta`, which has no table and no pruning, then checks that the engine doesn't claim one. A table that returns bounds as exact scores claims `mate 2` in both.

Both hold at every stage of this chapter, so they should stay green as you add each feature. If one goes red, suspect the feature you just added.

**Your TODOs (4):**

| Test | What to check |
|---|---|
| `sideToMoveChangesHash` | Same pieces, different side to move → different hash |
| `castlingRightsChangeHash` | Same pieces, different castling rights → different hash |
| `enPassantSquareChangesHash` | `1.e4 e5 2.Nf3` vs `1.Nf3 e5 2.e4`: same pieces, but only one has an en passant square |
| `mateDistanceSurvivesTheTable` | **Open-ended:** write a test that fails if `scoreToTT`/`scoreFromTT` don't adjust mate scores. Then break them on purpose to prove the test works. The test's comment explains why the table must be reused from a *different* root. |

After each feature in this chapter, run **every** chapter's tests (`mvn test`). Pruning bugs often show up as a mate test or a quiescence test going red in Chapter 7.

**Remember:** tests prove correctness, not strength. A change can pass every test and still make the engine weaker. That's what the matches in 9.8 are for.

## Suggested roadmap from here

| Step | Feature | Expected gain |
|---|---|---|
| 1 | Zobrist hashing + repetition detection | Fixes draws; required for the TT |
| 2 | Transposition table + hash move | Large |
| 3 | Killer moves + history heuristic | Medium |
| 4 | Null-move pruning | Large |
| 5 | PVS + late move reductions | Large |
| 6 | Tapered eval + passed pawns | Medium |
| 7 | Threaded search with `stop` | Usability |
| 8 | Bitboards | Speed (several times faster) |
| 9 | Eval tuning, then NNUE | Very large, but a lot of work |

## Resources

- **[Chess Programming Wiki](https://www.chessprogramming.org/Main_Page)**: the reference for every topic in this series
- **[Perft Results](https://www.chessprogramming.org/Perft_Results)**: for testing move generation
- **[Sunfish](https://github.com/thomasahle/sunfish)**: a complete engine in about 111 lines of Python, which makes the core ideas very easy to see
- **[Cute Chess](https://github.com/cutechess/cutechess)**: GUI and `cutechess-cli` for testing
- **[Talkchess (Computer Chess Club)](https://talkchess.com/)**: the main forum for engine authors

Good luck. Your first win against your own engine is fun, and your first *loss* to it is even better.

**Back to:** [the table of contents](../README.md)
