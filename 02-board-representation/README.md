# Chapter 2 — Board Representation & FEN

**Goal:** store a chess position in memory, load it from a standard text format (FEN), and print it.

**Where the code goes:** the types and small helpers in this chapter (`fileOf`, the piece constants, `Position`, `Move`, `START_FEN`...) are already given in `Constants.java`, `Position.java`, and `Move.java`, so read those sections to understand them. Your job is to implement `squareName`, `parseSquare`, `moveToString`, `loadFen` and `printBoard` in `src/main/java/chess/Chess.java`, replacing the placeholders there. Code blocks marked 📌 are already given.

## 2.1 Numbering the squares

We number squares 0–63, starting at a1 and going along each rank:

```
        a   b   c   d   e   f   g   h
   8   56  57  58  59  60  61  62  63
   7   48  49  50  51  52  53  54  55
   6   40  41  42  43  44  45  46  47
   5   32  33  34  35  36  37  38  39
   4   24  25  26  27  28  29  30  31
   3   16  17  18  19  20  21  22  23
   2    8   9  10  11  12  13  14  15
   1    0   1   2   3   4   5   6   7
```

With this layout:

- **file** (column, a–h → 0–7) = `square % 8`, or the faster equivalent `square & 7`
- **rank** (row, 1–8 → 0–7) = `square / 8`, or `square >> 3`
- **square** = `rank * 8 + file`
- Moving one rank **up** (toward Black) adds 8, and moving one rank down subtracts 8

Some squares are worth memorizing, because castling code uses them: **e1 = 4, e8 = 60, a1 = 0, h1 = 7, a8 = 56, h8 = 63.**

> 📌 *Already in `Constants.java`. Shown here for reference; don't copy it into `Chess.java`.*

```java
public static int fileOf(int sq) { return sq & 7; }
public static int rankOf(int sq) { return sq >> 3; }
public static int makeSquare(int file, int rank) { return rank * 8 + file; }
public static boolean onBoard(int file, int rank) {
    return file >= 0 && file < 8 && rank >= 0 && rank < 8;
}
```

> **Why `onBoard(file, rank)` and not `onBoard(square)`?** Because a square number alone can't tell you when you've *wrapped around* the edge. A knight on h1 (7) jumping "two right, one up" would land on 7 + 10 = 17, which is b3. That is a valid square number but an impossible knight move. Working with file and rank separately makes edge detection trivially correct. Chapter 3 relies on this.

## 2.2 Pieces and colors

> 📌 *Already in `Constants.java`. Shown here for reference; don't copy it into `Chess.java`.*

```java
public static final int EMPTY = 0, PAWN = 1, KNIGHT = 2, BISHOP = 3, ROOK = 4, QUEEN = 5, KING = 6;
public static final int WHITE = 1, BLACK = -1;
```

A square holds `color * type`:

| Value | Meaning |
|---|---|
| `0` | empty |
| `+1 … +6` | white pawn … white king |
| `-1 … -6` | black pawn … black king |

Useful idioms that follow from this:

```java
int type    = Math.abs(piece);      // what kind of piece, ignoring color
boolean mine   = piece * side > 0;  // belongs to the side 'side'
boolean theirs = piece * side < 0;  // belongs to the opponent
```

Making `WHITE = 1` and `BLACK = -1` has a second payoff: **`-side` is the opponent**, and a white pawn moves `+1` rank while a black pawn moves `-1` rank, so `rank + side` is "one step forward" for either color.

## 2.3 The Position class

A chess position is more than piece placement. You also need:

- **Whose turn it is**
- **Castling rights**: whether each king and rook have moved. You can't tell this from the board alone.
- **En passant square**: if the last move was a pawn double-push, the square it skipped
- **Halfmove clock**: moves since the last capture or pawn move, for the fifty-move rule
- **Fullmove number**: only used for FEN output

> 📌 *Already in `Constants.java` and `Position.java`. Shown here for reference.*

```java
public static final int CASTLE_WK = 1, CASTLE_WQ = 2, CASTLE_BK = 4, CASTLE_BQ = 8;

public class Position {
    public int[] board = new int[64];
    public int side = WHITE;
    public int castling = 0;    // bit flags: CASTLE_WK | CASTLE_WQ | ...
    public int ep = -1;         // en passant target square, or -1
    public int halfmove = 0;
    public int fullmove = 1;

    public Position copy() { return new Position(this); }
    public void reset() { ... }
}
```

**Why `pos.copy()`?** In Java, `Position next = pos;` only copies the *reference*, so mutating `next.board` would overwrite `pos.board` too. `pos.copy()` allocates a fresh `Position` and copies the 64-int array with `System.arraycopy`, giving us clean copy-make semantics.

**Why bit flags for castling?** There are four independent rights. Packing them into one integer means:

- test: `if ((pos.castling & CASTLE_WK) != 0)`
- remove: `pos.castling &= ~CASTLE_WK;`
- all 16 combinations fit in 0–15. This becomes useful for hashing in Chapter 9.

## 2.4 The Move record

> 📌 *Already in `Move.java`. Shown here for reference.*

```java
public record Move(int from, int to, int promo) {
    public static final Move NULL_MOVE = new Move(0, 0, EMPTY);

    public Move(int from, int to) {
        this(from, to, EMPTY);
    }

    public boolean isNull() {
        return from == to;
    }
}
```

Java `record` gives us an immutable value type with `from()`, `to()`, `promo()`, and free `.equals()` / `.hashCode()`!

Notice what's *not* stored: whether it's a capture, castling, or en passant. Those can all be worked out from the position:

- **Castling** = the king moves two squares
- **En passant** = a pawn moves to the `ep` square
- **Capture** = the target square is occupied

Keeping `Move` minimal keeps it simple. Real engines pack a move into a single 16-bit integer for speed. That's an optimization for later.

## 2.5 Square names and move text

Moves are written in *coordinate notation*: `e2e4`, `e1g1` for castling, and `e7e8q` for promotion. This is what UCI uses (Chapter 8), and it's much easier to parse than standard notation like `Nxf3+`.

```java
public static String squareName(int sq) {
    return "" + (char) ('a' + fileOf(sq)) + (char) ('1' + rankOf(sq));
}

public static int parseSquare(String s) {
    if (s == null || s.length() < 2) return -1;
    int file = s.charAt(0) - 'a';
    int rank = s.charAt(1) - '1';
    return onBoard(file, rank) ? makeSquare(file, rank) : -1;
}

public static String moveToString(Move m) {
    String s = squareName(m.from()) + squareName(m.to());
    if (m.promo() != EMPTY) s += " pnbrqk".charAt(m.promo());   // index 5 → 'q', 2 → 'n', etc.
    return s;
}
```

The string `" pnbrqk"` is a small lookup table: its character at index `QUEEN` (5) is `'q'`.

## 2.6 FEN: the standard position format

**FEN** (Forsyth–Edwards Notation) describes a full position in one line. Here is the starting position:

```
rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1
```

It has six space-separated fields:

| # | Field | Example | Meaning |
|---|---|---|---|
| 1 | Piece placement | `rnbqkbnr/pppppppp/8/...` | Ranks 8 → 1, separated by `/`. Uppercase = White, lowercase = Black. Digits = that many empty squares. |
| 2 | Side to move | `w` | `w` or `b` |
| 3 | Castling | `KQkq` | Any of `K Q k q`, or `-` |
| 4 | En passant | `-` or `e3` | The square *behind* a pawn that just double-pushed |
| 5 | Halfmove clock | `0` | For the fifty-move rule |
| 6 | Fullmove number | `1` | Starts at 1 and increments after Black moves |

`START_FEN` (the starting position) is already defined in `Constants.java`.

Note that the placement field starts at **rank 8** (Black's side), file a. So we start parsing at `rank = 7, file = 0`, move right along each rank, and step down a rank at each `/`.

```java
private static int pieceFromChar(char c) {
    return switch (Character.toLowerCase(c)) {
        case 'p' -> PAWN;
        case 'n' -> KNIGHT;
        case 'b' -> BISHOP;
        case 'r' -> ROOK;
        case 'q' -> QUEEN;
        case 'k' -> KING;
        default -> EMPTY;
    };
}

public static boolean loadFen(Position pos, String fen) {
    pos.reset();
    String[] parts = fen.trim().split("\\s+");
    if (parts.length == 0 || parts[0].isEmpty()) return false;

    String placement = parts[0];
    String side      = parts.length > 1 ? parts[1] : "w";
    String castling  = parts.length > 2 ? parts[2] : "-";
    String ep        = parts.length > 3 ? parts[3] : "-";
    try {
        if (parts.length > 4) pos.halfmove = Integer.parseInt(parts[4]);
        if (parts.length > 5) pos.fullmove = Integer.parseInt(parts[5]);
    } catch (NumberFormatException e) {
        return false;                                // a clock field isn't a number
    }

    int rank = 7, file = 0;
    for (int i = 0; i < placement.length(); i++) {
        char c = placement.charAt(i);
        if (c == '/') {
            rank--;
            file = 0;
        } else if (Character.isDigit(c)) {
            file += c - '0';
            if (file > 8) return false;              // too many squares in this rank
        } else {
            int type = pieceFromChar(c);
            if (type == EMPTY || !onBoard(file, rank)) return false;
            int color = Character.isUpperCase(c) ? WHITE : BLACK;
            pos.board[makeSquare(file, rank)] = color * type;
            file++;
        }
    }

    pos.side = side.equals("b") ? BLACK : WHITE;
    for (int i = 0; i < castling.length(); i++) {
        char c = castling.charAt(i);
        if (c == 'K') pos.castling |= CASTLE_WK;
        if (c == 'Q') pos.castling |= CASTLE_WQ;
        if (c == 'k') pos.castling |= CASTLE_BK;
        if (c == 'q') pos.castling |= CASTLE_BQ;
    }
    pos.ep = ep.equals("-") ? -1 : parseSquare(ep);
    return true;
}
```

Notes:

- `pos.reset();` clears everything first, so loading a second FEN into the same `Position` doesn't leave old pieces behind.
- The clock fields are optional in practice. Many tools omit them. If `parts.length <= 4`, the defaults (`0` and `1`) stay in place.
- `Integer.parseInt` throws `NumberFormatException` on text like `"x"`. Catching it keeps the promise in the method's signature: bad input returns `false` instead of crashing the program.
- A digit that pushes a rank past 8 squares (such as `9`, or `44` after a piece) is rejected too. Exercise 3 below finishes the job by checking each rank adds up to *exactly* 8.

## 2.7 Printing the board

You'll stare at this output a lot while debugging, so make it readable:

```java
public static void printBoard(Position pos) {
    String symbols = ".PNBRQK";
    for (int rank = 7; rank >= 0; rank--) {
        System.out.print((rank + 1) + "  ");
        for (int file = 0; file < 8; file++) {
            int piece = pos.board[makeSquare(file, rank)];
            char c = symbols.charAt(Math.abs(piece));
            if (piece < 0) c = Character.toLowerCase(c);
            System.out.print(c + " ");
        }
        System.out.println();
    }
    System.out.println("\n   a b c d e f g h");
    System.out.println((pos.side == WHITE ? "White" : "Black") + " to move");
}
```

## ✅ Checkpoint and tests

### See it

Compile, then print the start position:

```bash
mvn compile
java -cp target/classes chess.Main show
```

Expected (the "0 legal moves" line fills in after Chapter 4):

```
8  r n b q k b n r 
7  p p p p p p p p 
6  . . . . . . . . 
5  . . . . . . . . 
4  . . . . . . . . 
3  . . . . . . . . 
2  P P P P P P P P 
1  R N B Q K B N R 

   a b c d e f g h
White to move
0 legal moves:
```

Then try a less symmetric position. This one is called "Kiwipete", and you'll use it again in Chapter 4:

```bash
java -cp target/classes chess.Main show "r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/2N2Q1p/PPPBBPPP/R3K2R w KQkq - 0 1"
```

Compare your printout with the position in a chess app (most of them, including lichess's board editor, can import a FEN).

### 🧪 Tests: `src/test/java/chess/ch02/BoardTest.java`

```bash
mvn test -Dgroups=ch02
```

**Given (7):** `squaresFileAndRank`, `squaresNamesRoundTrip` (all 64 squares to text and back), `movesToString`, `fenStartPosition` (every field and several pieces), `fenBlackToMove`, `fenClockFieldsAreOptional`, `fenRejectsUnknownPieceLetter`.

**Your TODOs (6):**

| Test | What to check |
|---|---|
| `squaresOnBoard` | Corners are on the board; one step past any edge is not |
| `squaresParseRejectsInvalidText` | `"i1"`, `"a9"` and `"e"` give −1 |
| `movesToStringAllPromotions` | All four promotion letters |
| `fenStartPositionHas16PiecesEach` | Count the white and black pieces |
| `fenReadsEveryField` | Side, castling, en passant, both clocks from one FEN |
| `fenLoadingAgainClearsOldPieces` | Loading a second FEN doesn't leave old pieces behind |

Done when: **13 run, 0 failures, 0 skipped.**

## Exercises

1. **Write `toFen(Position pos)`**, the reverse of `loadFen`. Hint: count runs of empty squares while walking each rank, and emit the count before the next piece or at the end of the rank.
2. **Round-trip test:** for several FENs, check `toFen(fromFen(fen)).equals(fen)`. This catches bugs in both functions.
3. **Validate input:** make `loadFen` return `false` if a rank doesn't add up to exactly 8 squares, or if either side doesn't have exactly one king.

## Common pitfalls

- **Ranks upside down.** FEN starts at rank 8. If your board prints with White at the top, check `rank = 7` at the start.
- **Forgetting to reset the position** between FEN loads.
- **Confusing the en passant square.** It's the square the pawn *skipped over* (e3 after e2–e4), not the square the pawn is on.

## Further reading

- [Forsyth–Edwards Notation](https://www.chessprogramming.org/Forsyth-Edwards_Notation)
- [Square Mapping Considerations](https://www.chessprogramming.org/Square_Mapping_Considerations)

**Next:** [Chapter 3 — Move Generation](../03-move-generation/README.md)
