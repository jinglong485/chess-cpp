// Chapter 5 tests: evaluate().
//
// Evaluation tests check PROPERTIES ("a central knight beats a corner knight"),
// not exact numbers, so they keep passing when you tune the tables later.
//
// Tests marked TODO are yours to write. Remove the abort(...) line once done.
//
// Run:  mvn test -Dgroups=ch05
package chess.ch05;

import chess.Position;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static chess.Chess.evaluate;
import static chess.Constants.*;
import static chess.TestHelpers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.abort;

@Tag("ch05")
class EvalTest {

    @Test
    void startPositionIsZero() {
        assertEquals(0, evaluate(fromFen(START_FEN)));
    }

    @Test
    void scoreIsFromSideToMove() {
        Position white = fromFen("4k3/8/8/8/8/8/8/Q3K3 w - - 0 1");
        Position black = white.copy();
        black.side = BLACK;
        assertTrue(evaluate(white) > 0);
        assertEquals(-evaluate(white), evaluate(black));
    }

    @Test
    void extraQueenIsWorthAboutNinePawns() {
        // TODO: evaluate the start position WITHOUT Black's queen:
        //       "rnb1kbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"
        //       The score (White to move) should be between 800 and 1000.
        abort("TODO: write this test");
    }

    @Test
    void advancingCentrePawnHelpsWhite() {
        // TODO: play e2e4 from the start position. It is now Black's move, and
        //       White's position improved, so evaluate() must be NEGATIVE.
        abort("TODO: write this test");
    }

    @Test
    void centralKnightBeatsCornerKnight() {
        int centre = evaluate(fromFen("4k3/8/8/8/3N4/8/8/4K3 w - - 0 1"));
        int corner = evaluate(fromFen("4k3/8/8/8/8/8/8/N3K3 w - - 0 1"));
        assertTrue(centre > corner);
    }

    @Test
    void endgameKingPrefersTheCentre() {
        // TODO: with only kings on the board it's an endgame, so a centralized king
        //       is better. Compare White king on e4 ("7k/8/8/8/4K3/8/8/8 w - - 0 1")
        //       with White king on a1 ("7k/8/8/8/8/8/8/K7 w - - 0 1"): e4 must score higher.
        abort("TODO: write this test");
    }

    @Test
    void middlegameKingPrefersToBeCastled() {
        // TODO: with most pieces on the board, a castled king is safer than one in
        //       the centre. These two positions differ ONLY in the white king's square:
        //         king on g1: "rnbqkbnr/pppppppp/8/8/4P3/5N2/PPPP1PPP/RNBQ1BKR w kq - 0 1"
        //         king on e2: "rnbqkbnr/pppppppp/8/8/4P3/5N2/PPPPKPPP/RNBQ1B1R w kq - 0 1"
        //       The g1 position must score higher.
        abort("TODO: write this test");
    }

    // Symmetry: flipping the board and swapping colors must not change the score
    // for the side to move. This one test catches most table-indexing bugs.
    //
    // TODO: add at least three more positions to this list, including an
    //       endgame (few pieces) so the endgame king table gets tested too.
    //       Ideas: Kiwipete (Chapter 4), "8/2p5/3p4/KP5r/1R3p1k/8/4P1P1/8 w - - 0 1",
    //       "7k/8/8/8/4K3/8/8/8 w - - 0 1".
    @ParameterizedTest
    @ValueSource(strings = {
            "rnbqkbnr/pppppppp/8/8/4P3/8/PPPP1PPP/RNBQKBNR b KQkq e3 0 1",
            "rnbq1k1r/pp1Pbppp/2p5/8/2B5/8/PPP1NnPP/RNBQK2R w KQ - 1 8"
    })
    void mirroredPositionScoresTheSame(String fen) {
        Position pos = fromFen(fen);
        assertEquals(evaluate(pos), evaluate(mirror(pos)));
    }
}
