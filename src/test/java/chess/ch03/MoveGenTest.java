// Chapter 3 tests: pseudo-legal move generation and attack detection.
//
// These tests only use generateMoves() and isAttacked(), so they work
// before you write makeMove() and legalMoves() in Chapter 4.
//
// Tests marked TODO are yours to write. Remove the abort(...) line once done.
//
// Run:  mvn test -Dgroups=ch03
package chess.ch03;

import chess.Move;
import chess.Position;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;

import static chess.Chess.*;
import static chess.Constants.*;
import static chess.TestHelpers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.abort;

@Tag("ch03")
class MoveGenTest {

    // ---------- Basic moves for each piece ----------

    @Test
    void startPositionHas20Moves() {
        List<Move> moves = pseudoMoves(fromFen(START_FEN));
        assertEquals(20, moves.size());
        assertTrue(containsMove(moves, "e2e4"));
        assertTrue(containsMove(moves, "g1f3"));
        assertFalse(containsMove(moves, "e2e5"));
    }

    @Test
    void knightInCornerHasTwoMoves() {
        Position pos = fromFen("4k3/8/8/8/8/8/8/N3K3 w - - 0 1");
        List<Move> knight = movesFrom(pseudoMoves(pos), "a1");
        assertEquals(2, knight.size());
        assertTrue(containsMove(knight, "a1b3"));
        assertTrue(containsMove(knight, "a1c2"));
    }

    @Test
    void knightDoesNotWrapAroundTheBoard() {
        // TODO: a knight on h1 ("4k3/8/8/8/8/8/8/4K2N w - - 0 1") has exactly
        //       2 moves: h1f2 and h1g3. If you used square offsets (+10, +17...)
        //       instead of file/rank steps, it would also "jump" to the a/b files.
        abort("TODO: write this test");
    }

    @Test
    void rookStopsAtPieces() {
        // Rook a4, black pawn d4: the right-hand ray is b4, c4, d4 (capture) and stops.
        Position pos = fromFen("4k3/8/8/8/R2p4/8/8/4K3 w - - 0 1");
        List<Move> rook = movesFrom(pseudoMoves(pos), "a4");
        assertEquals(10, rook.size());        // 3 right + 4 up + 3 down
        assertTrue(containsMove(rook, "a4d4"));
        assertFalse(containsMove(rook, "a4e4"));
    }

    @Test
    void piecesNeverCaptureOwnPieces() {
        // TODO: in the start position, no generated move may land on a square
        //       holding one of White's own pieces. Loop over pseudoMoves(pos) and
        //       check pos.board[m.to()] * pos.side <= 0 for every move.
        abort("TODO: write this test");
    }

    // ---------- Pawns ----------

    @Test
    void pawnSingleAndDoublePush() {
        List<Move> moves = pseudoMoves(fromFen(START_FEN));
        assertTrue(containsMove(moves, "e2e3"));
        assertTrue(containsMove(moves, "e2e4"));
    }

    @Test
    void blockedPawnCannotPush() {
        // TODO: in "4k3/8/8/8/8/4n3/4P3/4K3 w - - 0 1" a knight on e3 blocks the
        //       e2 pawn. Check the pawn has no moves at all (movesFrom(..., "e2") is empty).
        abort("TODO: write this test");
    }

    @Test
    void doublePushNeedsBothSquaresEmpty() {
        // TODO: in "4k3/8/8/8/4n3/8/4P3/4K3 w - - 0 1" e3 is empty but e4 is not.
        //       The e2 pawn may play e2e3 but NOT e2e4.
        abort("TODO: write this test");
    }

    @Test
    void blackPawnsMoveDownTheBoard() {
        // TODO: after 1.e4 ("rnbqkbnr/pppppppp/8/8/4P3/8/PPPP1PPP/RNBQKBNR b KQkq e3 0 1")
        //       Black has 20 moves, including e7e6 and e7e5.
        abort("TODO: write this test");
    }

    @Test
    void pawnCapturesDiagonally() {
        Position pos = fromFen("4k3/8/8/3p1p2/4P3/8/8/4K3 w - - 0 1");
        List<Move> pawn = movesFrom(pseudoMoves(pos), "e4");
        assertEquals(3, pawn.size());
        assertTrue(containsMove(pawn, "e4d5"));
        assertTrue(containsMove(pawn, "e4f5"));
        assertTrue(containsMove(pawn, "e4e5"));
    }

    @Test
    void enPassantOnlyWhenSquareIsSet() {
        Position with = fromFen("4k3/8/8/3pP3/8/8/8/4K3 w - d6 0 1");
        Position without = fromFen("4k3/8/8/3pP3/8/8/8/4K3 w - - 0 1");
        assertTrue(containsMove(pseudoMoves(with), "e5d6"));
        assertFalse(containsMove(pseudoMoves(without), "e5d6"));
    }

    @Test
    void promotionGivesFourMoves() {
        Position pos = fromFen("4k3/1P6/8/8/8/8/8/4K3 w - - 0 1");
        List<Move> pawn = movesFrom(pseudoMoves(pos), "b7");
        assertEquals(4, pawn.size());
        for (String text : List.of("b7b8q", "b7b8r", "b7b8b", "b7b8n")) {
            assertTrue(containsMove(pawn, text), text);
        }
    }

    @Test
    void promotionWithCapture() {
        // TODO: in "r3k3/1P6/8/8/8/8/8/4K3 w - - 0 1" the b7 pawn can push to b8
        //       or capture the rook on a8, each with 4 promotion choices: 8 moves.
        //       Also check that b7a8q is one of them.
        abort("TODO: write this test");
    }

    // ---------- Castling ----------

    @Test
    void castlingBothSidesWhenAllowed() {
        List<Move> moves = pseudoMoves(fromFen("r3k2r/8/8/8/8/8/8/R3K2R w KQkq - 0 1"));
        assertTrue(containsMove(moves, "e1g1"));
        assertTrue(containsMove(moves, "e1c1"));
    }

    @Test
    void castlingBlackCastles() {
        // TODO: same position as above but with Black to move
        //       ("r3k2r/8/8/8/8/8/8/R3K2R b KQkq - 0 1"): e8g8 and e8c8 are generated.
        abort("TODO: write this test");
    }

    @Test
    void castlingNotWithoutRights() {
        // TODO: in "r3k2r/8/8/8/8/8/8/R3K2R w kq - 0 1" White has lost both castling
        //       rights, so neither e1g1 nor e1c1 may be generated.
        abort("TODO: write this test");
    }

    @Test
    void castlingNotOutOfCheck() {
        // TODO: in "4r1k1/8/8/8/8/8/8/R3K2R w KQ - 0 1" the rook on e8 gives check,
        //       so neither e1g1 nor e1c1 may be generated.
        abort("TODO: write this test");
    }

    @Test
    void castlingNotThroughAttackedSquare() {
        // The black rook on f8 attacks f1, which the king crosses when castling kingside.
        List<Move> moves = pseudoMoves(fromFen("4kr2/8/8/8/8/8/8/R3K2R w KQ - 0 1"));
        assertFalse(containsMove(moves, "e1g1"));
        assertTrue(containsMove(moves, "e1c1"));
    }

    @Test
    void castlingQueensideNeedsB1Empty() {
        // TODO: in "4k3/8/8/8/8/8/8/RN2K3 w Q - 0 1" a knight stands on b1.
        //       e1c1 must NOT be generated.
        abort("TODO: write this test");
    }

    @Test
    void castlingQueensideAllowedWhenOnlyB1IsAttacked() {
        // The king never crosses b1, so an attack on b1 does not prevent castling.
        List<Move> moves = pseudoMoves(fromFen("1r2k3/8/8/8/8/8/8/R3K3 w Q - 0 1"));
        assertTrue(containsMove(moves, "e1c1"));
    }

    // ---------- Captures-only mode (used by quiescence search in Chapter 7) ----------

    @Test
    void capturesOnlyReturnsOnlyCapturesAndPromotions() {
        Position pos = fromFen("r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/2N2Q1p/PPPBBPPP/R3K2R w KQkq - 0 1");
        List<Move> captures = pseudoMoves(pos, true);
        assertFalse(captures.isEmpty());
        for (Move m : captures) {
            boolean isCapture = pos.board[m.to()] * pos.side < 0
                    || (Math.abs(pos.board[m.from()]) == PAWN && m.to() == pos.ep);
            assertTrue(isCapture || m.promo() != EMPTY, () -> moveToString(m));
        }
        // And no capture or promotion is missing compared with the full generator.
        // (Count en passant and quiet promotions too, so this check stays correct
        // if you swap in a position that has them.)
        int expected = 0;
        for (Move m : pseudoMoves(pos)) {
            boolean isCapture = pos.board[m.to()] * pos.side < 0
                    || (Math.abs(pos.board[m.from()]) == PAWN && m.to() == pos.ep);
            if (isCapture || m.promo() != EMPTY) expected++;
        }
        assertEquals(expected, captures.size());
    }

    // ---------- Attack detection ----------

    @Test
    void attacksWhitePawnAttacksUpward() {
        Position pos = fromFen("4k3/8/8/8/8/8/4P3/4K3 w - - 0 1");
        assertTrue(isAttacked(pos, parseSquare("d3"), WHITE));
        assertTrue(isAttacked(pos, parseSquare("f3"), WHITE));
        assertFalse(isAttacked(pos, parseSquare("e3"), WHITE));   // a push is not an attack
    }

    @Test
    void attacksBlackPawnAttacksDownward() {
        // TODO: with a black pawn on e7 ("4k3/4p3/8/8/8/8/8/4K3 w - - 0 1"),
        //       d6 and f6 are attacked by BLACK, but e6 is not.
        //       This catches the most common bug in isAttacked().
        abort("TODO: write this test");
    }

    @Test
    void attacksSlidersAreBlocked() {
        Position pos = fromFen("4k3/8/8/8/r2P3K/8/8/8 w - - 0 1");
        assertTrue(isAttacked(pos, parseSquare("c4"), BLACK));
        assertTrue(isAttacked(pos, parseSquare("d4"), BLACK));    // the blocker itself is attacked
        assertFalse(isAttacked(pos, parseSquare("e4"), BLACK));   // behind the blocker
        assertTrue(isAttacked(pos, parseSquare("a8"), BLACK));
    }

    @Test
    void attacksKnightAndKing() {
        // TODO: in "4k3/8/8/8/8/8/8/1N2K3 w - - 0 1" (white knight b1, king e1):
        //       c3 is attacked by WHITE (knight), f2 is attacked (king), b2 is not.
        abort("TODO: write this test");
    }

    @Test
    void attacksInCheck() {
        Position pos = fromFen("4k3/8/8/8/8/8/8/r3K3 w - - 0 1");
        assertEquals(parseSquare("e1"), findKing(pos, WHITE));
        assertTrue(inCheck(pos, WHITE));
        assertFalse(inCheck(pos, BLACK));
    }
}
