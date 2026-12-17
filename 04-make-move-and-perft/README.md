# Chapter 4 — Making Moves & Perft Testing

**Goal:** apply a move to a position, filter out illegal moves, and then **prove** that your whole rules engine is correct.

**Where the code goes:** implement `makeMove`, `legalMoves`, `perft` and `divide` in `src/main/java/chess/Chess.java`. The private helper `clearCastlingRights` goes in `Chess.java` too.

This is the most important part of the series. A search built on a buggy move generator will play strange moves, and you'll waste days blaming the search. Perft finds these bugs first.

## 4.1 makeMove with copy-make

`makeMove` takes a position and a move, and returns a **new** position. The original is untouched.

It has seven steps:

1. Move the piece.
2. Handle pawn specials: remove the en passant victim, and replace the pawn on promotion.
3. Handle castling: move the rook too.
4. Set the new en passant square, if this was a double push.
5. Update castling rights.
6. Update the clocks.
7. Switch the side to move.

### Updating castling rights

You lose a castling right when:

- your **king moves** (lose both), or
- your **rook moves** from its corner (lose that side), or
- your rook is **captured** in its corner (lose that side).

There's a neat trick that covers all three cases: **any move that touches (`from` *or* `to`) one of the six key squares clears the related rights.** If something moves *from* e1, the king moved. If something moves *to* h8, whatever was on h8 was captured.

```java
private static void clearCastlingRights(Position pos, int sq) {
    switch (sq) {
        case 4  -> pos.castling &= ~(CASTLE_WK | CASTLE_WQ);  // e1
        case 60 -> pos.castling &= ~(CASTLE_BK | CASTLE_BQ);  // e8
        case 7  -> pos.castling &= ~CASTLE_WK;                // h1
        case 0  -> pos.castling &= ~CASTLE_WQ;                // a1
        case 63 -> pos.castling &= ~CASTLE_BK;                // h8
        case 56 -> pos.castling &= ~CASTLE_BQ;                // a8
    }
}
```

### The full method

```java
public static Position makeMove(Position pos, Move m) {
    Position next = pos.copy();
    int piece = pos.board[m.from()];
    int type = Math.abs(piece);
    int captured = pos.board[m.to()];

    // 1. Move the piece
    next.board[m.to()] = piece;
    next.board[m.from()] = EMPTY;

    // 2. Pawn specials: en passant capture and promotion
    if (type == PAWN) {
        if (m.to() == pos.ep) next.board[m.to() - 8 * pos.side] = EMPTY;
        if (m.promo() != EMPTY) next.board[m.to()] = m.promo() * pos.side;
    }

    // 3. Castling: the king moved two squares, so move the rook as well
    if (type == KING && Math.abs(m.to() - m.from()) == 2) {
        int rookFrom = (m.to() > m.from()) ? m.from() + 3 : m.from() - 4;
        int rookTo = (m.from() + m.to()) / 2;
        next.board[rookTo] = next.board[rookFrom];
        next.board[rookFrom] = EMPTY;
    }

    // 4. New en passant square
    next.ep = -1;
    if (type == PAWN && Math.abs(m.to() - m.from()) == 16) {
        next.ep = (m.from() + m.to()) / 2;
    }

    // 5. Castling rights
    clearCastlingRights(next, m.from());
    clearCastlingRights(next, m.to());

    // 6. Clocks
    next.halfmove = (type == PAWN || captured != EMPTY) ? 0 : pos.halfmove + 1;
    if (pos.side == BLACK) next.fullmove++;

    // 7. Other side to move
    next.side = -pos.side;
    return next;
}
```

Let's walk through the tricky lines:

- **`pos.copy()`:** creates a deep copy of `pos` (including its `int[64]` board array). Without `.copy()`, mutating `next` would corrupt `pos`.
- **En passant victim:** `m.to() - 8 * pos.side`. When White captures en passant onto d6, the black pawn is on d5, one rank *below* the landing square, so `-8`. For Black it's `+8`. Multiplying by `side` handles both.
- **Castling rook squares:** kingside (`e1→g1`, `to > from`) has the rook on h1 = e1 + 3. Queenside has the rook on a1 = e1 − 4. The rook always lands on the square the king passed over, which is the midpoint `(from + to) / 2`: f1 for kingside, d1 for queenside.
- **En passant square:** a double push moves 16 squares (two ranks). The skipped square is the midpoint.
- **We reset `ep` on every move.** En passant is only available immediately after the double push.

## 4.2 Legal moves

Now the filter from Chapter 3:

```java
public static List<Move> legalMoves(Position pos) {
    List<Move> pseudo = new ArrayList<>();
    List<Move> legal = new ArrayList<>();
    generateMoves(pos, pseudo);
    for (Move m : pseudo) {
        Position next = makeMove(pos, m);
        if (!inCheck(next, pos.side)) legal.add(m);
    }
    return legal;
}
```

Note `inCheck(next, pos.side)`: we check the side that **just moved**, not `next.side`.

Once you can produce legal moves, the end-of-game checks are simple:

- **Checkmate** = no legal moves *and* in check
- **Stalemate** = no legal moves *and not* in check

## 4.3 Perft: proving correctness

**Perft** ("performance test") counts every leaf node of the move tree to a fixed depth. Starting from a known position, the correct counts have been computed and verified by many independent engines. If your count matches, your move generator is almost certainly correct. If it doesn't, you have a bug, and perft will help you find exactly where.

```java
public static long perft(Position pos, int depth) {
    if (depth == 0) return 1;
    List<Move> moves = new ArrayList<>();
    generateMoves(pos, moves);
    long nodes = 0;
    for (Move m : moves) {
        Position next = makeMove(pos, m);
        if (inCheck(next, pos.side)) continue;
        nodes += perft(next, depth - 1);
    }
    return nodes;
}
```

### Reference values

These come from the [Chess Programming Wiki perft results page](https://www.chessprogramming.org/Perft_Results). Each test position stresses different rules.

**Position 1: start position**: `rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1`

| Depth | Nodes |
|---|---|
| 1 | 20 |
| 2 | 400 |
| 3 | 8,902 |
| 4 | 197,281 |
| 5 | 4,865,609 |
| 6 | 119,060,324 |

**Position 2: "Kiwipete"** (castling, en passant, pins, lots of tactics): `r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/2N2Q1p/PPPBBPPP/R3K2R w KQkq - 0 1`

| Depth | Nodes |
|---|---|
| 1 | 48 |
| 2 | 2,039 |
| 3 | 97,862 |
| 4 | 4,085,603 |

**Position 3** (endgame, en passant and discovered checks): `8/2p5/3p4/KP5r/1R3p1k/8/4P1P1/8 w - - 0 1`

| Depth | Nodes |
|---|---|
| 1 | 14 |
| 2 | 191 |
| 3 | 2,812 |
| 4 | 43,238 |
| 5 | 674,624 |

**Position 4** (promotions, castling rights lost by capture): `r3k2r/Pppp1ppp/1b3nbN/nP6/BBP1P3/q4N2/Pp1P2PP/R2Q1RK1 w kq - 0 1`

| Depth | Nodes |
|---|---|
| 1 | 6 |
| 2 | 264 |
| 3 | 9,467 |
| 4 | 422,333 |

**Position 5** (promotion with capture, checks): `rnbq1k1r/pp1Pbppp/2p5/8/2B5/8/PPP1NnPP/RNBQK2R w KQ - 1 8`

| Depth | Nodes |
|---|---|
| 1 | 44 |
| 2 | 1,486 |
| 3 | 62,379 |
| 4 | 2,103,487 |

On a modern JVM, start position depth 5 takes well under a second once HotSpot compiles the hot loops.

### Running perft from the command line

`Main.java` already has a perft mode:

```bash
mvn compile
java -cp target/classes chess.Main perft 5
java -cp target/classes chess.Main perft 4 "r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/2N2Q1p/PPPBBPPP/R3K2R w KQkq - 0 1"
```

## 4.4 Finding bugs with "divide"

When a perft number is wrong, you need to know **which move** leads to the wrong count. *Divide* (also called "perft split") prints the count under each root move separately:

```java
public static void divide(Position pos, int depth) {
    long total = 0;
    for (Move m : legalMoves(pos)) {
        long n = perft(makeMove(pos, m), depth - 1);
        System.out.println(moveToString(m) + ": " + n);
        total += n;
    }
    System.out.println("\nTotal: " + total);
}
```

Run it with `java -cp target/classes chess.Main divide 3 "<fen>"`.

### The debugging workflow

You need a trusted reference that prints divide output. Any established engine works. For example, Stockfish's `go perft N` command prints exactly this format. Using a reference program as a *debugging tool* doesn't add a dependency to your engine.

1. Run divide at the failing depth on your engine and on the reference.
2. Find a root move where the counts differ, for example `e1g1: 1985` vs `e1g1: 1986`.
3. Play that move to get the new position, write down its FEN, and run divide one depth lower.
4. Repeat until you're at depth 1, where the difference is a single missing or extra move. Now you know exactly which rule is broken.

This narrows a bug down mechanically in a few minutes, however deep it is hidden.

### What each failure usually means

| Symptom | Likely cause |
|---|---|
| Start position wrong at depth 3 or 4 | Pawn captures, or checks not filtered |
| Kiwipete wrong, start position fine | Castling rules, en passant, pins |
| Position 3 wrong | En passant that exposes the king along a rank (a classic) |
| Position 4 wrong | Promotions, or castling rights not removed when a rook is captured |
| Position 5 wrong | Promotion-captures, or check detection |

## ✅ Checkpoint and tests

This chapter has three test classes in `src/test/java/chess/ch04/`. Run them all with:

```bash
mvn test -Dgroups=ch04
```

### 🧪 `MakeMoveTest.java`

**Given (12):** the original position is untouched (copy-make), piece moves and side switches, double push sets the en passant square, en passant removes the captured pawn, promotion, all four castling moves (one parameterized test), losing rights by moving the king, losing rights when a rook is captured, and the halfmove clock.

**Your TODOs (8):**

| Test | What to check |
|---|---|
| `captureReplacesThePiece` | Rook takes queen: d5 has the rook, d1 is empty |
| `otherMovesClearEnPassantSquare` | After 1.e4 Nf6 the en passant square is gone |
| `blackEnPassant` | En passant works for Black too |
| `blackPromotion` | A black pawn promotes to a *black* queen |
| `castlingRightsRookMoveLosesOneSide` | Moving the h1 rook loses only kingside |
| `castlingRightsCastlingRemovesBothRights` | After castling, no white rights remain |
| `clocksCaptureResetsHalfmove` | A capture resets the halfmove clock |
| `clocksFullmoveIncrementsAfterBlackMoves` | The fullmove number counts full moves |

### 🧪 `LegalityTest.java`

**Given (4):** 20 legal moves at the start, a pinned piece can't move, the famous en passant that exposes the king, checkmate.

**Your TODOs (3):**

| Test | What to check |
|---|---|
| `mustEscapeCheck` | In check from a queen: exactly e1d2 and e1f1 |
| `noLegalMoveLeavesKingInCheck` | A property test over every legal move in three positions |
| `stalemate` | No legal moves, but not in check |

### 🧪 `PerftTest.java`

**Given:** perft for the start position (depths 1–4) and Kiwipete (depths 1–3), the slow deep cases (tagged `slow`), and a mirror test (the board flipped with colors swapped must give the same counts).

**Your TODO:** add a parameterized test for positions 3, 4 and 5, using the tables in 4.3. The placeholder test `todoAddPositions3To5` explains how. Delete it when you're done.

**Then run the slow tests once** (usually 10–25 seconds on a modern JVM):

```bash
mvn test -Dgroups=slow -DexcludedGroups=
```

Done when: **0 failures, 0 skipped**, and the deep tests pass. Don't move on until they do. Every later chapter assumes the rules are perfect.

## Exercises

1. **Bulk counting.** At `depth == 1`, perft can count legal moves without recursing to `depth == 0`. How much faster is depth 5?
2. **Detailed stats.** Extend perft to also count captures, en passant captures, castles, promotions, checks, and checkmates. The wiki page lists these for each position, so you can pinpoint bugs by category.
3. **Make/unmake.** As an experiment, write `makeMove`/`unmakeMove` that modify the position in place. You'll need to save the captured piece, the old castling rights, the en passant square, and the halfmove clock. Run perft to check it, then compare speeds. Engines often switch to this approach once they use bitboards.

## Further reading

- [Perft](https://www.chessprogramming.org/Perft)
- [Perft Results](https://www.chessprogramming.org/Perft_Results)
- [Copy-Make](https://www.chessprogramming.org/Copy-Make)

**Next:** [Chapter 5 — Evaluation](../05-evaluation/README.md)
