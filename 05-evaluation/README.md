# Chapter 5 — Evaluation

**Goal:** write a method that looks at one position, with no lookahead, and returns a number saying who is better and by how much.

**Where the code goes:** implement `evaluate` in `src/main/java/chess/Chess.java`. The piece-square tables, `KING_ENDGAME` and `tableIndex` go in `Chess.java` too. `PIECE_VALUE` is already in `Constants.java`.

## 5.1 Units and conventions

**Centipawns.** Scores are integers in hundredths of a pawn: `100` = one pawn advantage, `-250` = down two and a half pawns. Integers are fast and avoid floating-point surprises in the search.

**Side-relative.** `evaluate()` returns the score **from the point of view of the side to move**. A positive score means "good for whoever is about to move". We compute everything from White's point of view, then multiply by `pos.side` at the end. Chapter 6 explains why this convention (called *negamax*) simplifies the search.

## 5.2 Material

The most important term in any evaluation by far. Standard values:

> 📌 *Already in `Constants.java`. Shown here for reference; don't copy it into `Chess.java`.*

```java
public static final int[] PIECE_VALUE = {0, 100, 320, 330, 500, 900, 0};
//                                       -  P    N    B    R    Q    K
```

- The **king** is 0: both sides always have exactly one king, so it cancels out. Checkmate is handled by the search, not the evaluation.
- **Bishop slightly above knight** (330 vs 320) is a common, mild preference.
- These numbers come from a well-known starter set. Changing them by ±10% makes little difference at this stage.

Material alone already gives you an engine that wins pieces and avoids losing them, once search is added.

## 5.3 Piece-square tables (PSTs)

Material doesn't know that a knight in the centre is better than a knight in the corner. **Piece-square tables** add a bonus or penalty for each piece type on each square.

The tables below are written **the way you look at the board from White's side**: rank 8 at the top, rank 1 at the bottom. That makes them easy to read and edit.

```java
private static final int[][] PST = {
    {},
    { // Pawn
       0,  0,  0,  0,  0,  0,  0,  0,
      50, 50, 50, 50, 50, 50, 50, 50,
      10, 10, 20, 30, 30, 20, 10, 10,
       5,  5, 10, 25, 25, 10,  5,  5,
       0,  0,  0, 20, 20,  0,  0,  0,
       5, -5,-10,  0,  0,-10, -5,  5,
       5, 10, 10,-20,-20, 10, 10,  5,
       0,  0,  0,  0,  0,  0,  0,  0 },
    { // Knight
     -50,-40,-30,-30,-30,-30,-40,-50,
     -40,-20,  0,  0,  0,  0,-20,-40,
     -30,  0, 10, 15, 15, 10,  0,-30,
     -30,  5, 15, 20, 20, 15,  5,-30,
     -30,  0, 15, 20, 20, 15,  0,-30,
     -30,  5, 10, 15, 15, 10,  5,-30,
     -40,-20,  0,  5,  5,  0,-20,-40,
     -50,-40,-30,-30,-30,-30,-40,-50 },
    { // Bishop
     -20,-10,-10,-10,-10,-10,-10,-20,
     -10,  0,  0,  0,  0,  0,  0,-10,
     -10,  0,  5, 10, 10,  5,  0,-10,
     -10,  5,  5, 10, 10,  5,  5,-10,
     -10,  0, 10, 10, 10, 10,  0,-10,
     -10, 10, 10, 10, 10, 10, 10,-10,
     -10,  5,  0,  0,  0,  0,  5,-10,
     -20,-10,-10,-10,-10,-10,-10,-20 },
    { // Rook
       0,  0,  0,  0,  0,  0,  0,  0,
       5, 10, 10, 10, 10, 10, 10,  5,
      -5,  0,  0,  0,  0,  0,  0, -5,
      -5,  0,  0,  0,  0,  0,  0, -5,
      -5,  0,  0,  0,  0,  0,  0, -5,
      -5,  0,  0,  0,  0,  0,  0, -5,
      -5,  0,  0,  0,  0,  0,  0, -5,
       0,  0,  0,  5,  5,  0,  0,  0 },
    { // Queen
     -20,-10,-10, -5, -5,-10,-10,-20,
     -10,  0,  0,  0,  0,  0,  0,-10,
     -10,  0,  5,  5,  5,  5,  0,-10,
      -5,  0,  5,  5,  5,  5,  0, -5,
       0,  0,  5,  5,  5,  5,  0, -5,
     -10,  5,  5,  5,  5,  5,  0,-10,
     -10,  0,  5,  0,  0,  0,  0,-10,
     -20,-10,-10, -5, -5,-10,-10,-20 },
    { // King (middlegame)
     -30,-40,-40,-50,-50,-40,-40,-30,
     -30,-40,-40,-50,-50,-40,-40,-30,
     -30,-40,-40,-50,-50,-40,-40,-30,
     -30,-40,-40,-50,-50,-40,-40,-30,
     -20,-30,-30,-40,-40,-30,-30,-20,
     -10,-20,-20,-20,-20,-20,-20,-10,
      20, 20,  0,  0,  0,  0, 20, 20,
      20, 30, 10,  0,  0, 10, 30, 20 }
};
```

Read the tables like a chess player would:

- **Pawns**: pushing the centre pawns is rewarded; pawns on the 7th rank (about to promote) get +50. Note the −20 on d2/e2: it encourages the engine to move those pawns early.
- **Knights**: "a knight on the rim is dim". Corners are −50 and the centre is +20.
- **Rooks**: a bonus on the 7th rank, and a small bonus on d1/e1 (central files after castling).
- **King (middlegame)**: hide behind the pawns. g1/b1 (castled) are rewarded, and the centre is heavily penalized.

### The king in the endgame

When most pieces are gone, the king should do the opposite: walk to the centre and fight. So the king gets a second table:

```java
private static final int[] KING_ENDGAME = {
     -50,-40,-30,-20,-20,-30,-40,-50,
     -30,-20,-10,  0,  0,-10,-20,-30,
     -30,-10, 20, 30, 30, 20,-10,-30,
     -30,-10, 30, 40, 40, 30,-10,-30,
     -30,-10, 30, 40, 40, 30,-10,-30,
     -30,-10, 20, 30, 30, 20,-10,-30,
     -30,-30,  0,  0,  0,  0,-30,-30,
     -50,-30,-30,-30,-30,-30,-30,-50
};
```

## 5.4 Indexing the tables: the mirror trick

Our board is numbered with **a1 = 0** (Chapter 2), but the tables are written with **a8 first**. So for a **white** piece on square `sq`, the table index is "the same file, rank flipped":

```
tableIndex = makeSquare(file, 7 - rank)
```

For a **black** piece, we want the *same* tables seen from Black's side of the board, which is the board flipped vertically. Flipping twice cancels out, so for Black the table index is just `sq`:

```java
private static int tableIndex(int sq, int color) {
    return (color == WHITE) ? makeSquare(fileOf(sq), 7 - rankOf(sq)) : sq;
}
```

**Check it by hand:**

- White knight on **g1** (square 6): file 6, rank 0 → index `makeSquare(6, 7) = 62` → bottom row of the table, 7th entry = **−40**. ✓ (the knight's home square is mildly bad)
- Black knight on **g8** (square 62): index **62** → the same entry, **−40**. ✓ The two sides are symmetric.

## 5.5 Game phase: when is it "the endgame"?

A simple approach: add up the **non-pawn, non-king material** of both sides. In the start position that's 2 × (2×320 + 2×330 + 2×500 + 900) = 6,400. When it drops below about 1,300 (for example, one rook and a minor piece each), switch to the endgame king table.

```java
public static int evaluate(Position pos) {
    int nonPawnMaterial = 0;
    for (int sq = 0; sq < 64; sq++) {
        int type = Math.abs(pos.board[sq]);
        if (type != EMPTY && type != PAWN && type != KING) {
            nonPawnMaterial += PIECE_VALUE[type];
        }
    }
    boolean endgame = nonPawnMaterial <= 1300;

    int score = 0;
    for (int sq = 0; sq < 64; sq++) {
        int piece = pos.board[sq];
        if (piece == EMPTY) continue;
        int type = Math.abs(piece);
        int color = (piece > 0) ? WHITE : BLACK;
        int idx = tableIndex(sq, color);
        int value = PIECE_VALUE[type];
        value += (type == KING && endgame) ? KING_ENDGAME[idx] : PST[type][idx];
        score += color * value;
    }
    return score * pos.side;
}
```

### A better version: tapered evaluation

The hard switch above has a weakness: one capture can suddenly swing the king score by 50+ points. Stronger engines **blend** a middlegame score and an endgame score according to how much material remains:

```
phase = (remaining non-pawn material) / (starting non-pawn material)    // 1.0 → 0.0
score = mgScore * phase + egScore * (1 - phase)
```

In practice you use integers, for example a phase from 0 to 24, where a knight or bishop counts 1, a rook 2 and a queen 4. You keep *two* PSTs for every piece, not just the king. This is a great upgrade once everything else works. See the exercises.

## 5.6 Other evaluation terms (for later)

Once the engine works end to end, these are the classic additions, roughly in order of value:

| Term | Idea | Typical size |
|---|---|---|
| **Passed pawns** | No enemy pawns in front on the same or adjacent files, so it can't be stopped by pawns | +10 to +100, growing as it advances |
| **Bishop pair** | Two bishops work well together | +30 to +50 |
| **Doubled pawns** | Two of your pawns on one file | −10 to −20 each |
| **Isolated pawns** | No friendly pawns on adjacent files | −10 to −20 |
| **Mobility** | Number of squares a piece can move to | +2 to +5 per square |
| **Rook on open file** | No pawns on the rook's file | +10 to +25 |
| **King safety** | Pawn shield, enemy pieces near the king | Complex; can be large |

Here's how small such a term can be, using the bishop pair as an example:

```java
int whiteBishops = 0, blackBishops = 0;
for (int sq = 0; sq < 64; sq++) {
    if (pos.board[sq] == BISHOP) whiteBishops++;
    if (pos.board[sq] == -BISHOP) blackBishops++;
}
if (whiteBishops >= 2) score += 40;
if (blackBishops >= 2) score -= 40;
```

**Important:** every term you add makes `evaluate()` slower, and a slower eval means a shallower search. A small, fast evaluation plus a deep search usually beats a large, slow one. Add terms one at a time and **measure** whether each one actually helps (Chapter 9 explains how).

## ✅ Checkpoint and tests

### 🧪 Tests: `src/test/java/chess/ch05/EvalTest.java`

```bash
mvn test -Dgroups=ch05
```

Evaluation tests check **properties** ("a central knight beats a corner knight"), not exact numbers, so they keep passing when you tune the tables later.

**Given (5):** start position is 0, the score flips sign with the side to move, central knight beats corner knight, and a parameterized **symmetry test** (`evaluate(pos) == evaluate(mirror(pos))`) on two positions. The symmetry test catches most table-mirroring bugs from 5.4.

**Your TODOs (4, plus one list to extend):**

| Test | What to check |
|---|---|
| `extraQueenIsWorthAboutNinePawns` | Between 800 and 1000 |
| `advancingCentrePawnHelpsWhite` | After 1.e4 the score (Black to move) is negative |
| `endgameKingPrefersTheCentre` | The endgame king table is used |
| `middlegameKingPrefersToBeCastled` | The middlegame king table is used |
| `mirroredPositionScoresTheSame` values | Add at least three positions, including an endgame |

Done when: **0 failures, 0 skipped.**

## Exercises

1. **Symmetry test.** Look at `mirror(Position)` in `TestHelpers.java` and try adding more tricky asymmetric positions to `EvalTest`. This single test catches most evaluation bugs.
2. **Tapered eval.** Replace the endgame switch with a phase-blended score.
3. **Passed pawns.** Implement a passed pawn bonus that grows with the rank.
4. **Insufficient material.** Return 0 for K vs K, K+N vs K, and K+B vs K. Without this the engine might happily trade into a "won" endgame that is actually a draw.

## Further reading

- [Evaluation](https://www.chessprogramming.org/Evaluation)
- [Simplified Evaluation Function](https://www.chessprogramming.org/Simplified_Evaluation_Function), the source of the table style used here
- [Tapered Eval](https://www.chessprogramming.org/Tapered_Eval)

**Next:** [Chapter 6 — Minimax & Alpha-Beta](../06-search-basics/README.md)
