// Chapter 6 tests: negamax(), alphaBeta() and searchRoot().
//
// searchRoot() prints its result; CaptureStdout (TestHelpers.java)
// collects that output so tests can check it.
//
// Tests marked TODO are yours to write. Remove the abort(...) line once done.
//
// Run:  mvn test -Dgroups=ch06
package chess.ch06;

import chess.Move;
import chess.Position;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static chess.Chess.*;
import static chess.Constants.*;
import static chess.TestHelpers.CaptureStdout;
import static chess.TestHelpers.fromFen;
import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.abort;

@Tag("ch06")
class SearchBasicsTest {

    private static final String FOOLS_MATE =
            "rnb1kbnr/pppp1ppp/8/4p3/6Pq/5P2/PPPPP2P/RNBQKBNR w KQkq - 1 3";  // White is mated
    private static final String STALEMATE =
            "7k/5Q2/6K1/8/8/8/8/8 b - - 0 1";                                // Black is stalemated

    // ---------- End of game scores ----------

    @Test
    void negamaxScoresCheckmateAsLoss() {
        assertEquals(-MATE, negamax(fromFen(FOOLS_MATE), 1, 0));
    }

    @Test
    void negamaxScoresStalemateAsDraw() {
        // TODO: negamax(STALEMATE position, depth 1, ply 0) must return 0.
        abort("TODO: write this test");
    }

    @Test
    void negamaxLaterMatesAreLessExtreme() {
        // TODO: the same mated position found further from the root must score
        //       closer to zero, so the engine prefers faster mates.
        //       Check negamax(FOOLS_MATE position, 1, 3) == -MATE + 3.
        abort("TODO: write this test");
    }

    @Test
    void alphaBetaFiftyMoveRuleIsDraw() {
        // TODO: White has an extra queen. With halfmove = 0
        //       ("4k3/8/8/8/8/8/8/Q3K3 w - - 0 80") alphaBeta(pos, 2, -INF, INF, 0) is
        //       positive, but with halfmove = 100 ("4k3/8/8/8/8/8/8/Q3K3 w - - 100 80")
        //       it must be exactly 0.
        abort("TODO: write this test");
    }

    // ---------- Alpha-beta gives the same answer as plain negamax ----------

    @ParameterizedTest
    @ValueSource(strings = {
            "r1bqkbnr/pppp1ppp/2n5/4p3/2B1P3/5N2/PPPP1PPP/RNBQK2R b KQkq - 3 3",
            "8/2p5/3p4/KP5r/1R3p1k/8/4P1P1/8 w - - 0 1",
            "4k3/8/2p5/3p4/8/8/8/3QK3 w - - 0 1"
    })
    void alphaBetaMatchesNegamaxAtDepth3(String fen) {
        Position pos = fromFen(fen);
        assertEquals(negamax(pos, 3, 0), alphaBeta(pos, 3, -INF, INF, 0));
    }

    // ---------- searchRoot picks moves ----------

    @Test
    void searchRootFindsScholarsMate() {
        Position pos = fromFen("r1bqkb1r/pppp1ppp/2n2n2/4p2Q/2B1P3/8/PPPP1PPP/RNB1K1NR w KQkq - 4 4");
        try (CaptureStdout capture = new CaptureStdout()) {
            Move best = searchRoot(pos, 2);
            assertEquals("h5f7", moveToString(best));
            assertTrue(capture.getOutput().contains("score 99999"), capture.getOutput());  // MATE - 1
        }
    }

    @Test
    void searchRootFindsBackRankMate() {
        // TODO: in "6k1/5ppp/8/8/8/8/5PPP/3R2K1 w - - 0 1" searchRoot(pos, 2) must
        //       return d1d8. Wrap the call in a try (CaptureStdout ...) to keep output quiet.
        abort("TODO: write this test");
    }

    @Test
    void searchRootCapturesAHangingQueen() {
        // TODO: in "4k3/8/8/3q4/8/8/8/3RK3 w - - 0 1" the black queen is undefended.
        //       searchRoot(pos, 2) must return d1d5.
        abort("TODO: write this test");
    }
}
