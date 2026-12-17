// Chapter 4 tests: legalMoves() — the legality filter.
//
// Tests marked TODO are yours to write. Remove the abort(...) line once done.
//
// Run:  mvn test -Dgroups=ch04
package chess.ch04;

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

@Tag("ch04")
class LegalityTest {

    @Test
    void startPositionHas20LegalMoves() {
        assertEquals(20, legalMoves(fromFen(START_FEN)).size());
    }

    @Test
    void pinnedPieceCannotMove() {
        Position pos = fromFen("4k3/4r3/8/8/8/8/4B3/4K3 w - - 0 1");
        assertFalse(movesFrom(pseudoMoves(pos), "e2").isEmpty());   // the bishop has pseudo-legal moves...
        assertTrue(movesFrom(legalMoves(pos), "e2").isEmpty());     // ...but none are legal
    }

    @Test
    void mustEscapeCheck() {
        // TODO: in "4k3/8/8/8/8/8/3q4/4K3 w - - 0 1" the queen on d2 checks the king.
        //       White has exactly 2 legal moves: e1d2 (take the queen) and e1f1.
        abort("TODO: write this test");
    }

    @Test
    void enPassantThatExposesKingIsIllegal() {
        // bxc6 e.p. removes both pawns from rank 5 and opens the rook's line to the king.
        Position pos = fromFen("8/8/8/KPp4r/8/8/8/4k3 w - c6 0 1");
        assertTrue(containsMove(pseudoMoves(pos), "b5c6"));
        assertFalse(containsMove(legalMoves(pos), "b5c6"));
    }

    @Test
    void noLegalMoveLeavesKingInCheck() {
        // TODO: a property test. For each of these positions:
        //         START_FEN
        //         "r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/2N2Q1p/PPPBBPPP/R3K2R w KQkq - 0 1"
        //         "4k3/8/8/8/8/8/3q4/4K3 w - - 0 1"
        //       play every move from legalMoves(pos), and check that the side that
        //       just moved is not in check: inCheck(makeMove(pos, m), pos.side) is false.
        //       Tip: pass a message supplier so failures say which move broke:
        //         assertFalse(..., () -> fen + " " + moveToString(m));
        abort("TODO: write this test");
    }

    @Test
    void checkmate() {
        // Fool's mate: White is checkmated.
        Position pos = fromFen("rnb1kbnr/pppp1ppp/8/4p3/6Pq/5P2/PPPPP2P/RNBQKBNR w KQkq - 1 3");
        assertTrue(legalMoves(pos).isEmpty());
        assertTrue(inCheck(pos, pos.side));
    }

    @Test
    void stalemate() {
        // TODO: in "7k/5Q2/6K1/8/8/8/8/8 b - - 0 1" Black has no legal moves
        //       but is NOT in check. Check both facts.
        abort("TODO: write this test");
    }
}
