# Chapter 3 — Move Generation

**Goal:** given a position, list every move the side to move can make, and be able to answer "is this square attacked?"

**Where the code goes:** implement `isAttacked`, `findKing`, `inCheck` and `generateMoves` in `src/main/java/chess/Chess.java`. The direction tables and the private helper methods (`generatePawnMoves`, `generateLeaperMoves`...) also go in `Chess.java`.

This is the most bug-prone part of any engine. Go slowly. Chapter 4 shows you how to *prove* your generator is correct.

## 3.1 Pseudo-legal vs legal moves

Generating perfectly legal moves directly is hard, because you would have to handle pins, discovered checks, and moving out of check. Instead, almost every engine uses a two-step approach:

1. **Generate pseudo-legal moves**: moves that follow each piece's movement rules, *ignoring* whether they leave your own king in check.
2. **Filter**: play each move on a copy of the position, and throw it away if your king is now attacked.

This is simpler and handles every tricky case (pins, checks, king walking into attack) with one rule. The filtering is done in Chapter 4. This chapter generates the pseudo-legal moves.

## 3.2 Direction tables

We describe movement as `{fileStep, rankStep}` pairs:

```java
private static final int[][] KNIGHT_DIRS = {
    {1, 2}, {2, 1}, {2, -1}, {1, -2}, {-1, -2}, {-2, -1}, {-2, 1}, {-1, 2}
};
private static final int[][] KING_DIRS = {
    {1, 0}, {1, 1}, {0, 1}, {-1, 1}, {-1, 0}, {-1, -1}, {0, -1}, {1, -1}
};
private static final int[][] BISHOP_DIRS = {{1, 1}, {1, -1}, {-1, 1}, {-1, -1}};
private static final int[][] ROOK_DIRS   = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
```

The queen uses both the bishop and the rook directions, so it doesn't need a table of its own.

> **The wrap-around bug.** A common beginner approach is square offsets: a knight moves `+6, +10, +15, +17, -6, -10, -15, -17`. But `h1 + 10 = 17 = b3`, which is a "knight move" that teleports across the board. Using `(file, rank)` steps and checking `onBoard(f, r)` makes this bug impossible.

## 3.3 Pieces fall into three families

| Family | Pieces | Behaviour |
|---|---|---|
| **Leapers** | Knight, King | Jump to fixed squares; can't be blocked |
| **Sliders** | Bishop, Rook, Queen | Move along a ray until blocked |
| **Pawns** | Pawn | Different capture and move directions, plus double push, promotion, and en passant |

Castling is handled separately because it involves two pieces.

Every generator takes a `capturesOnly` flag. You won't need it until Chapter 7, where the quiescence search wants *only* captures, but adding it now saves you rewriting these methods later.

### Leapers (knight and king)

```java
private static void generateLeaperMoves(Position pos, int sq, int[][] dirs,
                                        List<Move> moves, boolean capturesOnly) {
    int us = pos.side;
    for (int[] d : dirs) {
        int f = fileOf(sq) + d[0], r = rankOf(sq) + d[1];
        if (!onBoard(f, r)) continue;
        int to = makeSquare(f, r);
        int target = pos.board[to];
        if (target * us > 0) continue;              // own piece
        if (capturesOnly && target == EMPTY) continue;
        moves.add(new Move(sq, to, EMPTY));
    }
}
```

`target * us > 0` means "same sign as us", that is, our own piece. Empty squares (0) and enemy pieces pass.

### Sliders (bishop, rook, queen)

Walk along each ray. Stop at the board edge, stop *before* your own piece, and stop *on* an enemy piece (capturing it):

```java
private static void generateSliderMoves(Position pos, int sq, int[][] dirs,
                                        List<Move> moves, boolean capturesOnly) {
    int us = pos.side;
    for (int[] d : dirs) {
        int f = fileOf(sq) + d[0], r = rankOf(sq) + d[1];
        while (onBoard(f, r)) {
            int to = makeSquare(f, r);
            int target = pos.board[to];
            if (target * us > 0) break;             // blocked by own piece
            if (target == EMPTY) {
                if (!capturesOnly) moves.add(new Move(sq, to, EMPTY));
            } else {
                moves.add(new Move(sq, to, EMPTY)); // capture, then the ray stops
                break;
            }
            f += d[0];
            r += d[1];
        }
    }
}
```

### Pawns

Pawns have the most rules:

1. Move **forward** one square, but only onto an *empty* square. They never capture forward.
2. From the starting rank, move forward **two** squares if *both* squares are empty.
3. **Capture diagonally** forward, only onto an enemy piece…
4. …or onto the **en passant** square.
5. On reaching the last rank, **promote**, which generates four moves: queen, rook, bishop, knight.

Because `WHITE = 1` and `BLACK = -1`, "forward" for either color is simply `rank + side`.

```java
private static final int[] PROMO_PIECES = {QUEEN, ROOK, BISHOP, KNIGHT};
private static final int[] PAWN_CAPTURE_FILES = {-1, 1};

private static void addPawnMove(List<Move> moves, int from, int to) {
    int toRank = rankOf(to);
    if (toRank == 7 || toRank == 0) {
        for (int promo : PROMO_PIECES) moves.add(new Move(from, to, promo));
    } else {
        moves.add(new Move(from, to, EMPTY));
    }
}

private static void generatePawnMoves(Position pos, int sq, List<Move> moves, boolean capturesOnly) {
    int us = pos.side;
    int file = fileOf(sq), rank = rankOf(sq);
    int forward = rank + us;                    // rank + 1 for White, rank - 1 for Black
    int startRank = (us == WHITE) ? 1 : 6;
    boolean promotes = (forward == 7 || forward == 0);

    // Pushes
    int one = makeSquare(file, forward);
    if (pos.board[one] == EMPTY) {
        if (!capturesOnly || promotes) addPawnMove(moves, sq, one);
        if (!capturesOnly && rank == startRank) {
            int two = makeSquare(file, forward + us);
            if (pos.board[two] == EMPTY) moves.add(new Move(sq, two, EMPTY));
        }
    }

    // Captures, including en passant
    for (int df : PAWN_CAPTURE_FILES) {
        int f = file + df;
        if (!onBoard(f, forward)) continue;
        int to = makeSquare(f, forward);
        if (pos.board[to] * us < 0 || to == pos.ep) addPawnMove(moves, sq, to);
    }
}
```

Details worth noticing:

- We never check `onBoard` for the forward square. A pawn can never stand on the last rank (it would have promoted), so one step forward is always on the board.
- The double push is only checked when the single push square is empty. You can't jump over a piece.
- In captures-only mode we still include promotions. Promoting is so valuable that the quiescence search (Chapter 7) treats it like a capture.
- En passant needs no special check of which pawn is there: the `ep` square is only set immediately after the opponent's double push, so if it's set, the capture is valid.

## 3.4 Attack detection: "Is this square attacked?"

You need this for two things:

- **Legality**: after making a move, is our king attacked?
- **Castling**: the king may not castle out of, through, or into check.

The trick is to **look outward from the target square**, as if a "super-piece" stood there:

- Look a knight's jump away. Is there an enemy knight? → attacked.
- Look along each diagonal until you hit a piece. Is it an enemy bishop or queen? → attacked.
- Look along each line until you hit a piece. Is it an enemy rook or queen? → attacked.
- Look one step in each direction. Is there an enemy king? → attacked.
- Look at the two squares a pawn would attack *from*. Is there an enemy pawn? → attacked.

This works because attacks are symmetric: if a knight on b1 attacks c3, then a knight standing on c3 "attacks" b1.

```java
public static boolean isAttacked(Position pos, int sq, int by) {
    int file = fileOf(sq), rank = rankOf(sq);

    // 1. Pawns: an attacking pawn stands one rank "behind" sq from its own point of view.
    int pawnRank = rank - by;
    for (int df : PAWN_CAPTURE_FILES) {
        int f = file + df;
        if (onBoard(f, pawnRank) && pos.board[makeSquare(f, pawnRank)] == by * PAWN) return true;
    }

    // 2. Knights
    for (int[] d : KNIGHT_DIRS) {
        int f = file + d[0], r = rank + d[1];
        if (onBoard(f, r) && pos.board[makeSquare(f, r)] == by * KNIGHT) return true;
    }

    // 3. King
    for (int[] d : KING_DIRS) {
        int f = file + d[0], r = rank + d[1];
        if (onBoard(f, r) && pos.board[makeSquare(f, r)] == by * KING) return true;
    }

    // 4. Diagonal sliders (bishop, queen)
    for (int[] d : BISHOP_DIRS) {
        int f = file + d[0], r = rank + d[1];
        while (onBoard(f, r)) {
            int piece = pos.board[makeSquare(f, r)];
            if (piece != EMPTY) {
                if (piece == by * BISHOP || piece == by * QUEEN) return true;
                break;
            }
            f += d[0];
            r += d[1];
        }
    }

    // 5. Straight sliders (rook, queen)
    for (int[] d : ROOK_DIRS) {
        int f = file + d[0], r = rank + d[1];
        while (onBoard(f, r)) {
            int piece = pos.board[makeSquare(f, r)];
            if (piece != EMPTY) {
                if (piece == by * ROOK || piece == by * QUEEN) return true;
                break;
            }
            f += d[0];
            r += d[1];
        }
    }
    return false;
}
```

**The pawn direction is the trickiest line in this method.** A *white* pawn (`by = +1`) attacks upward, so a white pawn attacking e4 stands on rank 3 (d3 or f3), which is `rank - 1`. A black pawn attacking e4 stands on rank 5, which is `rank + 1`. Both cases are `rank - by`.

Two small helpers complete the picture:

```java
public static int findKing(Position pos, int color) {
    for (int sq = 0; sq < 64; sq++) {
        if (pos.board[sq] == color * KING) return sq;
    }
    return -1;
}

public static boolean inCheck(Position pos, int color) {
    return isAttacked(pos, findKing(pos, color), -color);
}
```

## 3.5 Castling

Castling is legal only when **all** of these hold:

1. The castling right is still present: neither the king nor that rook has moved, and the rook hasn't been captured.
2. The king and rook are on their original squares.
3. Every square **between** the king and rook is empty. For queenside that includes b1, which the king never crosses.
4. The king is **not currently in check**.
5. The king does not pass **through** an attacked square.
6. The king does not land **on** an attacked square.

```java
private static void generateCastlingMoves(Position pos, List<Move> moves) {
    int us = pos.side, them = -us;
    int king = (us == WHITE) ? 4 : 60;               // e1 or e8
    int kingSide = (us == WHITE) ? CASTLE_WK : CASTLE_BK;
    int queenSide = (us == WHITE) ? CASTLE_WQ : CASTLE_BQ;

    if (pos.board[king] != us * KING) return;
    if (isAttacked(pos, king, them)) return;         // no castling out of check

    if ((pos.castling & kingSide) != 0 && pos.board[king + 3] == us * ROOK &&
        pos.board[king + 1] == EMPTY && pos.board[king + 2] == EMPTY &&
        !isAttacked(pos, king + 1, them) && !isAttacked(pos, king + 2, them)) {
        moves.add(new Move(king, king + 2, EMPTY));
    }

    if ((pos.castling & queenSide) != 0 && pos.board[king - 4] == us * ROOK &&
        pos.board[king - 1] == EMPTY && pos.board[king - 2] == EMPTY && pos.board[king - 3] == EMPTY &&
        !isAttacked(pos, king - 1, them) && !isAttacked(pos, king - 2, them)) {
        moves.add(new Move(king, king - 2, EMPTY));
    }
}
```

A castling move is encoded as the **king's** move, two squares sideways: `e1g1` or `e1c1`. This is also how UCI writes it. Rule 6 (landing square) is checked here, and it would also be caught by the legality filter, but checking here is clearer.

## 3.6 Putting it together

`Chess.java` already provides the two-argument overload `generateMoves(pos, moves)` that delegates to `generateMoves(pos, moves, false)`. Implement the three-argument method:

```java
public static void generateMoves(Position pos, List<Move> moves, boolean capturesOnly) {
    for (int sq = 0; sq < 64; sq++) {
        int piece = pos.board[sq];
        if (piece * pos.side <= 0) continue;         // empty square or enemy piece
        switch (Math.abs(piece)) {
            case PAWN   -> generatePawnMoves(pos, sq, moves, capturesOnly);
            case KNIGHT -> generateLeaperMoves(pos, sq, KNIGHT_DIRS, moves, capturesOnly);
            case KING   -> generateLeaperMoves(pos, sq, KING_DIRS, moves, capturesOnly);
            case BISHOP -> generateSliderMoves(pos, sq, BISHOP_DIRS, moves, capturesOnly);
            case ROOK   -> generateSliderMoves(pos, sq, ROOK_DIRS, moves, capturesOnly);
            case QUEEN  -> {
                generateSliderMoves(pos, sq, BISHOP_DIRS, moves, capturesOnly);
                generateSliderMoves(pos, sq, ROOK_DIRS, moves, capturesOnly);
            }
        }
    }
    if (!capturesOnly) generateCastlingMoves(pos, moves);
}
```

## ✅ Checkpoint and tests

### 🧪 Tests: `src/test/java/chess/ch03/MoveGenTest.java`

```bash
mvn test -Dgroups=ch03
```

These tests only use `generateMoves()` (through the `pseudoMoves()` helper) and `isAttacked()`, so they work before you've written anything from Chapter 4.

**Given (14):** 20 moves in the start position, knight in the corner, rook stopped by a piece, pawn pushes, pawn captures, en passant only when the square is set, promotion to four pieces, castling both ways, no castling through an attacked square, queenside castling allowed when only b1 is attacked (a subtle rule!), captures-only mode, white pawn attack direction, sliders blocked, and `inCheck`.

**Your TODOs (12):**

| Test | What to check |
|---|---|
| `knightDoesNotWrapAroundTheBoard` | A knight on h1 has exactly 2 moves (the wrap-around bug from 3.2) |
| `piecesNeverCaptureOwnPieces` | No move lands on a friendly piece |
| `blockedPawnCannotPush` | A pawn with a piece in front has no moves |
| `doublePushNeedsBothSquaresEmpty` | e2e3 allowed, e2e4 not, when only e4 is blocked |
| `blackPawnsMoveDownTheBoard` | Black has 20 moves after 1.e4, including e7e5 |
| `promotionWithCapture` | 8 promotion moves when a capture is also possible |
| `castlingBlackCastles` | e8g8 and e8c8 |
| `castlingNotWithoutRights` | No castling once the rights are gone |
| `castlingNotOutOfCheck` | No castling while in check |
| `castlingQueensideNeedsB1Empty` | A piece on b1 prevents queenside castling |
| `attacksBlackPawnAttacksDownward` | The most common `isAttacked` bug |
| `attacksKnightAndKing` | Knight and king attacks |

Done when: **26 run, 0 failures, 0 skipped.** Remaining bugs that these tests miss will be caught by Chapter 4's perft tests.

## Exercises

1. **Count by piece type.** Print how many moves each piece type generates in Kiwipete (Chapter 2). It's good practice at reading your own output.
2. **Attack map.** Write a method that prints an 8×8 grid marking every square attacked by White. Visual checks catch pawn-direction bugs instantly.
3. **Performance.** Time generating moves for the start position one million times (warm up the JIT first with ~50,000 iterations). Remember the number, so you can compare it after trying optimizations.

## Common pitfalls

- **Pawn captures in the wrong direction for Black.** Test both colors separately.
- **Pawns capturing forward**, or pushing onto an occupied square.
- **Double push jumping over a piece.** Both squares must be empty.
- **Queenside castling forgetting b1/b8 must be empty.** The king doesn't cross it, but the rook does.
- **Castling while in check**, or through an attacked square.

## Further reading

- [Move Generation](https://www.chessprogramming.org/Move_Generation)
- [Pseudo-Legal Move](https://www.chessprogramming.org/Pseudo-Legal_Move)
- [Castling](https://www.chessprogramming.org/Castling)

**Next:** [Chapter 4 — Making Moves & Perft Testing](../04-make-move-and-perft/README.md)
