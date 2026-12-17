// Chapter 2 tests: squares, move text and FEN loading.
//
// Tests marked TODO are yours to write. Each one says what to check.
// Remove the abort(...) line once you've written the assertions.
//
// Run:  mvn test -Dgroups=ch02
package chess.ch02;

import chess.Move;
import chess.Position;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static chess.Chess.*;
import static chess.Constants.*;
import static chess.TestHelpers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.abort;

@Tag("ch02")
class BoardTest {

    // ---------- Square helpers (these are given in Constants.java) ----------

    @Test
    void squaresFileAndRank() {
        assertEquals(0, fileOf(0));              // a1
        assertEquals(0, rankOf(0));
        assertEquals(7, fileOf(63));             // h8
        assertEquals(7, rankOf(63));
        assertEquals(4, makeSquare(4, 0));       // e1
        assertEquals(60, makeSquare(4, 7));      // e8
    }

    @Test
    void squaresOnBoard() {
        // TODO: check that onBoard() accepts the corners (0, 0) and (7, 7),
        //       and rejects (-1, 0), (8, 0) and (0, 8).
        abort("TODO: write this test");
    }

    // ---------- squareName / parseSquare ----------

    @Test
    void squaresNamesRoundTrip() {
        assertEquals("a1", squareName(0));
        assertEquals("e4", squareName(28));
        assertEquals("h8", squareName(63));
        for (int sq = 0; sq < 64; sq++) {
            assertEquals(sq, parseSquare(squareName(sq)));
        }
    }

    @Test
    void squaresParseRejectsInvalidText() {
        // TODO: parseSquare must return -1 for text that isn't a square.
        //       Try "i1" (no i-file), "a9" (no 9th rank) and "e" (too short).
        abort("TODO: write this test");
    }

    // ---------- moveToString ----------

    @Test
    void movesToString() {
        assertEquals("e2e4", moveToString(new Move(12, 28, EMPTY)));
        assertEquals("e7e8q", moveToString(new Move(52, 60, QUEEN)));
    }

    @Test
    void movesToStringAllPromotions() {
        // TODO: a promotion from e7 (52) to e8 (60) must end in the right letter:
        //       QUEEN -> "e7e8q", ROOK -> "e7e8r", BISHOP -> "e7e8b", KNIGHT -> "e7e8n".
        abort("TODO: write this test");
    }

    // ---------- loadFen ----------

    @Test
    void fenStartPosition() {
        Position pos = fromFen(START_FEN);
        assertEquals(WHITE, pos.side);
        assertEquals(CASTLE_WK | CASTLE_WQ | CASTLE_BK | CASTLE_BQ, pos.castling);
        assertEquals(-1, pos.ep);
        assertEquals(0, pos.halfmove);
        assertEquals(1, pos.fullmove);

        assertEquals(KING, pieceAt(pos, "e1"));
        assertEquals(QUEEN, pieceAt(pos, "d1"));
        assertEquals(PAWN, pieceAt(pos, "a2"));
        assertEquals(-KING, pieceAt(pos, "e8"));
        assertEquals(-QUEEN, pieceAt(pos, "d8"));
        assertEquals(-PAWN, pieceAt(pos, "h7"));
        assertEquals(EMPTY, pieceAt(pos, "e4"));
    }

    @Test
    void fenStartPositionHas16PiecesEach() {
        // TODO: load START_FEN, count the positive (white) and negative (black)
        //       entries in pos.board, and check there are 16 of each.
        abort("TODO: write this test");
    }

    @Test
    void fenReadsEveryField() {
        // TODO: load "r3k2r/8/8/3pP3/8/8/8/R3K2R w Kq d6 7 42" and check:
        //       side == WHITE, castling == (CASTLE_WK | CASTLE_BQ),
        //       ep == parseSquare("d6"), halfmove == 7, fullmove == 42.
        abort("TODO: write this test");
    }

    @Test
    void fenBlackToMove() {
        Position pos = fromFen("4k3/8/8/8/8/8/8/4K3 b - - 0 1");
        assertEquals(BLACK, pos.side);
    }

    @Test
    void fenClockFieldsAreOptional() {
        Position pos = fromFen("4k3/8/8/8/8/8/8/4K3 w - -");
        assertEquals(0, pos.halfmove);
        assertEquals(1, pos.fullmove);
    }

    @Test
    void fenLoadingAgainClearsOldPieces() {
        // TODO: load START_FEN into a Position, then load "4k3/8/8/8/8/8/8/4K3 w - - 0 1"
        //       into the SAME Position. Check that exactly 2 squares are occupied.
        abort("TODO: write this test");
    }

    @Test
    void fenRejectsUnknownPieceLetter() {
        Position pos = new Position();
        assertFalse(loadFen(pos, "4k2x/8/8/8/8/8/8/4K3 w - - 0 1"));
    }
}
