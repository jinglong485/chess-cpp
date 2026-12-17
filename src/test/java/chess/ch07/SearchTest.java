// Chapter 7 tests: the Engine class (quiescence, ordering, iterative deepening).
//
// Search tests use a FIXED DEPTH with a huge time limit, so the result is the
// same on every machine. Time-limited searches reach different depths on
// different computers and would make the tests flaky.
//
// Tests marked TODO are yours to write. Remove the abort(...) line once done.
//
// Run:  mvn test -Dgroups=ch07
package chess.ch07;

import chess.Engine;
import chess.Move;
import chess.Position;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.List;
import java.util.stream.Stream;

import static chess.Chess.*;
import static chess.Constants.*;
import static chess.TestHelpers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.abort;

@Tag("ch07")
class SearchTest {

    private Engine engine;
    private String output;

    @BeforeEach
    void setUp() {
        engine = new Engine();
        output = "";
    }

    private String bestMove(String fen, int depth) {
        Position pos = fromFen(fen);
        try (CaptureStdout capture = new CaptureStdout()) {
            Move m = engine.think(pos, 60_000, depth);
            output = capture.getOutput();
            return moveToString(m);
        }
    }

    // ---------- Mates ----------

    // TODO: add a third case where BLACK delivers mate: the fool's mate,
    //       "rnbqkbnr/pppp1ppp/8/4p3/6P1/5P2/PPPPP2P/RNBQKBNR b KQkq - 0 2" -> "d8h4".
    static Stream<Arguments> mateInOnePositions() {
        return Stream.of(
                Arguments.of("6k1/5ppp/8/8/8/8/5PPP/3R2K1 w - - 0 1", "d1d8"),                                // back rank
                Arguments.of("r1bqkb1r/pppp1ppp/2n2n2/4p2Q/2B1P3/8/PPPP1PPP/RNB1K1NR w KQkq - 4 4", "h5f7")   // scholar's mate
        );
    }

    @ParameterizedTest(name = "mate in 1 -> {1}")
    @MethodSource("mateInOnePositions")
    void mateInOneFindsTheMate(String fen, String expectedMove) {
        assertEquals(expectedMove, bestMove(fen, 4));
        assertTrue(output.contains("score mate 1"), output);
    }

    @Test
    void findsMateInTwo() {
        // Several moves mate in two here, so check the score rather than the move.
        bestMove("k7/8/2K5/8/8/8/8/7R w - - 0 1", 5);
        assertTrue(output.contains("score mate 2"), output);
    }

    @Test
    void seesItIsGettingMated() {
        // TODO: in "k7/8/1K6/8/8/8/8/6R1 b - - 0 1" Black's only move is Kb8,
        //       and then Rg8 is mate. Search to depth 4 and check that `output`
        //       contains "score mate -1".
        abort("TODO: write this test");
    }

    // ---------- Material and the horizon effect ----------

    @Test
    void capturesAHangingQueen() {
        assertEquals("d1d5", bestMove("4k3/8/8/3q4/8/8/8/3RK3 w - - 0 1", 3));
    }

    @Test
    void quiescenceAvoidsTakingADefendedPawnWithTheQueen() {
        // At depth 1 without quiescence, Qxd5 looks like "+1 pawn".
        // With quiescence, the engine sees ...cxd5 and leaves the pawn alone.
        assertNotEquals("d1d5", bestMove("4k3/8/2p5/3p4/8/8/8/3QK3 w - - 0 1", 1));
    }

    // ---------- Edge cases ----------

    @Test
    void returnsNullMoveWhenThereAreNoLegalMoves() {
        // TODO: in the stalemate "7k/5Q2/6K1/8/8/8/8/8 b - - 0 1" think() has no move
        //       to return. Check that the returned Move has from() == to() (i.e. m.isNull()).
        abort("TODO: write this test");
    }

    @Test
    void returnsALegalMove() {
        // TODO: for START_FEN and Kiwipete
        //       ("r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/2N2Q1p/PPPBBPPP/R3K2R w KQkq - 0 1"),
        //       the move from bestMove(fen, 3) must be in legalMoves() of that position.
        abort("TODO: write this test");
    }

    @Test
    void respectsTheTimeLimit() {
        // TODO: call engine.think(startPosition, 200) (no depth limit) and measure
        //       how long it takes with System.nanoTime(). It must finish in
        //       under 1000 ms. The margin is generous on purpose: timing tests are
        //       the main cause of tests that fail randomly.
        abort("TODO: write this test");
    }

    // ---------- Move ordering and score formatting ----------

    @Test
    void moveOrderingMvvLva() {
        // The c4 pawn and the d1 queen can both capture the queen on d5.
        Position pos = fromFen("4k3/8/8/3q4/2P5/8/8/3QK3 w - - 0 1");
        int pawnTakesQueen = moveScore(pos, findMove(pos, "c4d5"));
        int queenTakesQueen = moveScore(pos, findMove(pos, "d1d5"));
        int quiet = moveScore(pos, findMove(pos, "e1f2"));
        assertTrue(pawnTakesQueen > queenTakesQueen);
        assertTrue(queenTakesQueen > quiet);
        assertEquals(0, quiet);
    }

    @Test
    void moveOrderingPutsCapturesFirst() {
        Position pos = fromFen("4k3/8/8/3q4/2P5/8/8/3QK3 w - - 0 1");
        List<Move> moves = legalMoves(pos);
        orderMoves(pos, moves);
        assertFalse(moves.isEmpty());
        assertEquals("c4d5", moveToString(moves.get(0)));   // pawn takes queen: the best capture
    }

    @Test
    void mateScoresFormatScore() {
        // TODO: check formatScore():
        //       35          -> "cp 35"
        //       MATE - 1    -> "mate 1"   (we mate at ply 1)
        //       MATE - 3    -> "mate 2"   (we mate at ply 3: our 2nd move)
        //       -MATE + 2   -> "mate -1"  (we are mated at ply 2)
        abort("TODO: write this test");
    }
}
