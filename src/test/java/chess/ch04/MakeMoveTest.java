// Chapter 4 tests: makeMove().
//
// Helpers used here (from TestHelpers.java):
//   findMove(pos, "e2e4")         the legal move with that text
//   playMoves(pos, "e2e4 e7e5")   play several moves, return the new position
//   pieceAt(pos, "e4")            the piece on a square
//
// Tests marked TODO are yours to write. Remove the abort(...) line once done.
//
// Run:  mvn test -Dgroups=ch04
package chess.ch04;

import chess.Position;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.stream.Stream;

import static chess.Chess.*;
import static chess.Constants.*;
import static chess.TestHelpers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.abort;

@Tag("ch04")
class MakeMoveTest {

    private static final String CASTLE_FEN = "r3k2r/8/8/8/8/8/8/R3K2R w KQkq - 0 1";

    @Test
    void doesNotModifyTheOriginal() {
        Position before = fromFen(START_FEN);
        Position copy = before.copy();
        makeMove(before, findMove(before, "e2e4"));
        assertArrayEquals(copy.board, before.board);
        assertEquals(copy.side, before.side);
    }

    @Test
    void movesThePieceAndSwitchesSide() {
        Position pos = playMoves(fromFen(START_FEN), "g1f3");
        assertEquals(EMPTY, pieceAt(pos, "g1"));
        assertEquals(KNIGHT, pieceAt(pos, "f3"));
        assertEquals(BLACK, pos.side);
    }

    @Test
    void captureReplacesThePiece() {
        // TODO: in "4k3/8/8/3q4/8/8/8/3RK3 w - - 0 1" play d1d5 (rook takes queen).
        //       Afterwards d5 holds a white ROOK and d1 is EMPTY.
        abort("TODO: write this test");
    }

    // ---------- En passant ----------

    @Test
    void doublePushSetsEnPassantSquare() {
        Position pos = playMoves(fromFen(START_FEN), "e2e4");
        assertEquals(parseSquare("e3"), pos.ep);
        pos = playMoves(pos, "d7d5");
        assertEquals(parseSquare("d6"), pos.ep);
    }

    @Test
    void otherMovesClearEnPassantSquare() {
        // TODO: from the start position play "e2e4 g8f6". The knight move must
        //       clear the en passant square: pos.ep == -1.
        abort("TODO: write this test");
    }

    @Test
    void enPassantRemovesTheCapturedPawn() {
        Position pos = playMoves(fromFen("4k3/8/8/3pP3/8/8/8/4K3 w - d6 0 1"), "e5d6");
        assertEquals(PAWN, pieceAt(pos, "d6"));
        assertEquals(EMPTY, pieceAt(pos, "d5"));   // the black pawn is gone
        assertEquals(EMPTY, pieceAt(pos, "e5"));
    }

    @Test
    void blackEnPassant() {
        // TODO: in "4k3/8/8/8/3pP3/8/8/4K3 b - e3 0 1" Black plays d4e3.
        //       Check e3 holds a black pawn (-PAWN) and the white pawn on e4 is gone.
        abort("TODO: write this test");
    }

    // ---------- Promotion ----------

    @Test
    void promotionReplacesThePawn() {
        Position pos = playMoves(fromFen("4k3/1P6/8/8/8/8/8/4K3 w - - 0 1"), "b7b8n");
        assertEquals(KNIGHT, pieceAt(pos, "b8"));
        assertEquals(EMPTY, pieceAt(pos, "b7"));
    }

    @Test
    void blackPromotion() {
        // TODO: in "4k3/8/8/8/8/8/1p6/4K3 b - - 0 1" Black plays b2b1q.
        //       b1 must now hold a BLACK queen, i.e. -QUEEN.
        abort("TODO: write this test");
    }

    // ---------- Castling: one parameterized test covers all four cases ----------

    static Stream<Arguments> allFourCastles() {
        return Stream.of(
                Arguments.of("e1g1", "g1", "h1", "f1"),
                Arguments.of("e1c1", "c1", "a1", "d1"),
                Arguments.of("e8g8", "g8", "h8", "f8"),
                Arguments.of("e8c8", "c8", "a8", "d8")
        );
    }

    @ParameterizedTest(name = "castle {0}")
    @MethodSource("allFourCastles")
    void castlingMovesKingAndRook(String move, String kingTo, String rookFrom, String rookTo) {
        Position pos = fromFen(CASTLE_FEN);
        if (move.charAt(1) == '8') pos.side = BLACK;
        int color = pos.side;

        Position next = makeMove(pos, findMove(pos, move));
        assertEquals(color * KING, pieceAt(next, kingTo));
        assertEquals(color * ROOK, pieceAt(next, rookTo));
        assertEquals(EMPTY, pieceAt(next, rookFrom));
    }

    // ---------- Castling rights ----------

    @Test
    void castlingRightsKingMoveLosesBoth() {
        Position pos = playMoves(fromFen(CASTLE_FEN), "e1f1");
        assertEquals(CASTLE_BK | CASTLE_BQ, pos.castling);
    }

    @Test
    void castlingRightsRookMoveLosesOneSide() {
        // TODO: from CASTLE_FEN play h1h2. White loses only kingside castling:
        //       castling == (CASTLE_WQ | CASTLE_BK | CASTLE_BQ).
        abort("TODO: write this test");
    }

    @Test
    void castlingRightsCapturedRookLosesThatSide() {
        // Ra1xa8: White loses queenside (rook left a1), Black loses queenside (rook captured).
        Position pos = playMoves(fromFen(CASTLE_FEN), "a1a8");
        assertEquals(CASTLE_WK | CASTLE_BK, pos.castling);
    }

    @Test
    void castlingRightsCastlingRemovesBothRights() {
        // TODO: from CASTLE_FEN play e1g1. White has castled, so it keeps no rights:
        //       castling == (CASTLE_BK | CASTLE_BQ).
        abort("TODO: write this test");
    }

    // ---------- Clocks ----------

    @Test
    void clocksHalfmoveCountsQuietMovesAndResets() {
        Position pos = playMoves(fromFen(START_FEN), "g1f3");
        assertEquals(1, pos.halfmove);
        pos = playMoves(pos, "b8c6");
        assertEquals(2, pos.halfmove);
        pos = playMoves(pos, "e2e4");          // pawn move resets
        assertEquals(0, pos.halfmove);
    }

    @Test
    void clocksCaptureResetsHalfmove() {
        // TODO: load "4k3/8/8/3q4/8/8/8/3RK3 w - - 10 30" (halfmove clock 10)
        //       and play the capture d1d5. The halfmove clock must reset to 0.
        abort("TODO: write this test");
    }

    @Test
    void clocksFullmoveIncrementsAfterBlackMoves() {
        // TODO: from the start position, after e2e4 fullmove is still 1;
        //       after e7e5 as well it becomes 2.
        abort("TODO: write this test");
    }
}
