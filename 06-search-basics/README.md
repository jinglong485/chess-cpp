# Chapter 6 — Minimax & Alpha-Beta

**Goal:** make the engine *think*: look ahead several moves and choose the move that leads to the best position, assuming the opponent also plays their best.

**Where the code goes:** implement `negamax`, `alphaBeta` and `searchRoot` in `src/main/java/chess/Chess.java`. `INF` and `MATE` are already in `Constants.java`. Chapter 7 replaces these methods with the `Engine` class, but keep them: their tests are a useful reference, and they cost nothing.

## 6.1 The game tree

From any position, each legal move leads to a new position, which has its own moves, and so on. This forms a **tree**:

```
                         [current position]           ← ply 0 (you to move)
                     /           |           \
                 e2e4          d2d4          g1f3      ← ply 1 (your moves)
               /  |  \        /  |  \       /  |  \
            e7e5 c7c5 ...  d7d5 g8f6 ...  ...  ...     ← ply 2 (their replies)
             ...                                        ← and so on
```

A **ply** is one move by one side (a "half-move"). "Depth 4" means looking 4 plies ahead: your move, their reply, your move, their reply.

The tree grows explosively. Chess averages about 35 legal moves per position, so:

| Depth | Positions (≈ 35^depth) |
|---|---|
| 1 | 35 |
| 2 | 1,225 |
| 4 | 1.5 million |
| 6 | 1.8 billion |
| 8 | 2.3 trillion |

We can only search a small part of this, so everything in Chapters 6, 7 and 9 is about searching **smarter**: skipping branches that can't matter.

## 6.2 Minimax

At the bottom of the search (the **leaves**), we call `evaluate()`. Then we pass scores back up the tree:

- On **your** turn, you choose the move with the **maximum** score.
- On **their** turn, they choose the move with the **minimum** score (the worst for you).

That's **minimax**. It assumes the opponent always plays the move that's best for them.

## 6.3 Negamax: one method instead of two

Writing separate "max" and "min" methods duplicates code. Because our evaluation is **side-relative** (Chapter 5), we can use this identity:

> A position worth **+X** to me is worth **−X** to my opponent.

So every node simply **maximizes**, and negates the score it gets back from its children:

```
score(position) = max over moves of ( −score(position after move) )
```

This is **negamax**, and it's why `evaluate()` multiplies by `pos.side` at the end.

```java
// INF = 1_000_000 and MATE = 100_000 are defined in Constants.java.

public static int negamax(Position pos, int depth, int ply) {
    if (depth == 0) return evaluate(pos);

    List<Move> moves = new ArrayList<>();
    generateMoves(pos, moves);

    int best = -INF;
    int legal = 0;
    for (Move m : moves) {
        Position next = makeMove(pos, m);
        if (inCheck(next, pos.side)) continue;       // illegal: skip
        legal++;
        int score = -negamax(next, depth - 1, ply + 1);
        if (score > best) best = score;
    }
    if (legal == 0) return inCheck(pos, pos.side) ? -MATE + ply : 0;
    return best;
}
```

Notice that we filter illegal moves inside the loop instead of calling `legalMoves()` first. The result is the same, but it avoids making each move twice.

### Checkmate and stalemate scores

If there are no legal moves:

- **in check → checkmate.** That's the worst possible outcome, so return a huge negative number.
- **not in check → stalemate.** That's a draw, so return 0.

Why `-MATE + ply` instead of just `-MATE`? Because **a faster mate is better**. A mate found at ply 3 scores `-(−100000 + 3)` = 99,997 for the winner, and a mate at ply 5 scores 99,995. The engine prefers the faster one. Without the `ply` term, the engine can "play with its food": it sees a mate, but keeps finding a different mate a few moves later, and never actually delivers it.

`MATE` must be larger than any material score could be. 100,000 is comfortably above even nine queens (8,100).

## 6.4 Alpha-beta pruning

Minimax looks at every node. **Alpha-beta** gets the *exact same answer* while skipping branches that can't change the result.

### The intuition

You're choosing between moves. You've already found that move A gives you **+50**.

Now you look at move B. You check the opponent's *first* reply to B and find it leaves you at **−200**.

Do you need to look at the opponent's other replies to B? **No.** B is already worth *at most* −200 to you (the opponent can choose that reply, or something even better for them). Since A guarantees +50, you'll never play B. Stop searching it. This is a **cutoff**.

### Alpha and beta

We pass two bounds down the tree:

- **alpha**: the best score *we* are already guaranteed elsewhere. We won't accept anything worse.
- **beta**: the best score the *opponent* is guaranteed elsewhere. If we find something ≥ beta, the opponent will avoid this position entirely, so we can stop.

A move scoring:

- **≤ alpha** → not an improvement; ignore it.
- **between alpha and beta** → a new best move; raise alpha.
- **≥ beta** → too good, the opponent won't allow it. **Cut off** and return immediately.

In negamax form, when we recurse, the child sees the window from its own point of view, so the bounds are **swapped and negated**: `(-beta, -alpha)`.

```java
public static int alphaBeta(Position pos, int depth, int alpha, int beta, int ply) {
    if (pos.halfmove >= 100) return 0;               // fifty-move rule: draw
    if (depth == 0) return evaluate(pos);

    List<Move> moves = new ArrayList<>();
    generateMoves(pos, moves);

    int legal = 0;
    for (Move m : moves) {
        Position next = makeMove(pos, m);
        if (inCheck(next, pos.side)) continue;
        legal++;
        int score = -alphaBeta(next, depth - 1, -beta, -alpha, ply + 1);
        if (score >= beta) return beta;              // fail-hard beta cutoff
        if (score > alpha) alpha = score;
    }
    if (legal == 0) return inCheck(pos, pos.side) ? -MATE + ply : 0;
    return alpha;
}
```

> **A rules nuance:** the fifty-move check comes first because it's cheap, but in real chess a checkmate ends the game at once, so a mate delivered on the hundredth half-move still wins. This code scores that rare position as a draw. Engines usually accept this, since it almost never matters. If you want to be exact, move the check below the move loop: `if (legal == 0)` handles mate and stalemate first, and only then `if (pos.halfmove >= 100) return 0;`.

This style is called **fail-hard**: the return value is always clamped inside `[alpha, beta]`. There's also *fail-soft*, which returns the true best score even when it's outside the window. That gives slightly more information but is a bit trickier. Stick with fail-hard for now.

### How much does it save?

Alpha-beta prunes most when **the best move is searched first**. With perfect ordering, it searches about the *square root* of the minimax tree, which in practice means **twice the depth** in the same time. With random ordering it saves much less. This is why Chapter 7 spends so much effort on *move ordering*.

Here are real numbers from this tutorial's algorithm (Black to move after `1.e4 e5 2.Nf3 Nc6 3.Bc4`, without move ordering):

| Depth | Minimax nodes | Alpha-beta nodes |
|---|---|---|
| 2 | 1,048 | 754 |
| 3 | 32,072 | 2,980 |
| 4 | 1,040,115 | 55,035 |

At depth 4, alpha-beta already searches about 19× fewer nodes, and the gap widens with every extra ply.

## 6.5 The root: choosing an actual move

The methods above return a **score**, but we need a **move**. At the top level (the "root") we loop over the moves ourselves and remember which one produced the best score:

```java
public static Move searchRoot(Position pos, int depth) {
    Move best = Move.NULL_MOVE;
    int alpha = -INF, beta = INF;
    for (Move m : legalMoves(pos)) {
        int score = -alphaBeta(makeMove(pos, m), depth - 1, -beta, -alpha, 1);
        if (score > alpha) {
            alpha = score;
            best = m;
        }
    }
    System.out.println("best " + moveToString(best) + " score " + alpha);
    return best;
}
```

## ✅ Checkpoint and tests

### 🧪 Tests: `src/test/java/chess/ch06/SearchBasicsTest.java`

```bash
mvn test -Dgroups=ch06
```

`searchRoot()` prints its result. The tests use `CaptureStdout` to read that output.

**Given (5):** checkmate scores `-MATE`, alpha-beta returns *exactly* the same score as plain negamax on three positions (the key property of alpha-beta), and `searchRoot` finds the scholar's mate with score 99999 (`MATE − 1`).

**Your TODOs (5):**

| Test | What to check |
|---|---|
| `negamaxScoresStalemateAsDraw` | Stalemate scores 0 |
| `negamaxLaterMatesAreLessExtreme` | A mate at ply 3 scores `-MATE + 3` |
| `alphaBetaFiftyMoveRuleIsDraw` | An extra queen is worth nothing at halfmove 100 |
| `searchRootFindsBackRankMate` | d1d8 |
| `searchRootCapturesAHangingQueen` | d1d5 |

Done when: **0 failures, 0 skipped.** Then do the node-count experiment from 6.4 by hand: it's the best way to *feel* why alpha-beta matters.

## Exercises

1. **Prove equivalence.** For 20 random positions, assert that `negamax(pos, 3, 0) == alphaBeta(pos, 3, -INF, INF, 0)`.
2. **Find the horizon effect.** Search a position where a capture is possible at exactly the last ply. The engine will happily "win" a pawn with its queen at the leaf, without seeing the recapture one ply beyond. This is the motivation for Chapter 7.
3. **Principal variation.** Make the search return the whole best line (for example `e2e4 e7e5 g1f3 …`), not just the first move. Hint: each node keeps a small list of moves and copies its best child's line after the best move.

## Further reading

- [Minimax](https://www.chessprogramming.org/Minimax)
- [Negamax](https://www.chessprogramming.org/Negamax)
- [Alpha-Beta](https://www.chessprogramming.org/Alpha-Beta)
- [Checkmate scoring](https://www.chessprogramming.org/Score#Mate_Scores)

**Next:** [Chapter 7 — Search Improvements](../07-search-improvements/README.md)
