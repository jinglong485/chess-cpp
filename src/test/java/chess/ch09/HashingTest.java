// Chapter 9 tests: Zobrist hashing, repetition detection, transposition table.
//
// Tests marked TODO are yours to write. Remove the abort(...) line once done.
//
// Run:  mvn test -Dgroups=ch09
package chess.ch09;

import chess.Engine;
import chess.Move;
import chess.Position;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static chess.Chess.*;
import static chess.Constants.*;
import static chess.TestHelpers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.abort;

@Tag("ch09")
class HashingTest {

    @BeforeEach
    void setUp() {
        initZobrist();
    }

    @Test
    void samePositionSameHash() {
        assertEquals(computeHash(fromFen(START_FEN)), computeHash(fromFen(START_FEN)));
    }

    @Test
    void transpositionsGiveTheSameHash() {
        Position a = playMoves(fromFen(START_FEN), "g1f3 g8f6 b1c3");
        Position b = playMoves(fromFen(START_FEN), "b1c3 g8f6 g1f3");
        assertEquals(computeHash(a), computeHash(b));
    }

    @Test
    void sideToMoveChangesHash() {
        // TODO: take the start position, make a copy with side = BLACK,
        //       and check the two hashes differ.
        abort("TODO: write this test");
    }

    @Test
    void castlingRightsChangeHash() {
        // TODO: "r3k2r/8/8/8/8/8/8/R3K2R w KQkq - 0 1" and
        //       "r3k2r/8/8/8/8/8/8/R3K2R w Kkq - 0 1" differ only in castling rights.
        //       Their hashes must differ.
        abort("TODO: write this test");
    }

    @Test
    void enPassantSquareChangesHash() {
        // TODO: "e2e4 e7e5 g1f3" and "g1f3 e7e5 e2e4" (from the start position) reach
        //       the same pieces, but only the second has an en passant square (e3),
        //       because its last move was a double push. Check the hashes DIFFER.
        abort("TODO: write this test");
    }

    @Test
    void noCollisionsInSmallTree() {
        // Collect every position reachable in 3 plies. Different positions
        // must get different hashes.
        Set<String> positions = new HashSet<>();
        Set<Long> hashes = new HashSet<>();
        List<Position> frontier = List.of(fromFen(START_FEN));
        for (int ply = 0; ply < 3; ply++) {
            List<Position> next = new ArrayList<>();
            for (Position pos : frontier) {
                for (Move m : legalMoves(pos)) {
                    next.add(makeMove(pos, m));
                }
            }
            frontier = next;
        }
        for (Position pos : frontier) {
            String key = Arrays.toString(pos.board) + "/" + pos.side + "/" + pos.castling + "/" + pos.ep;
            positions.add(key);
            hashes.add(computeHash(pos));
        }
        assertEquals(positions.size(), hashes.size());
    }

    // ---------- Repetition detection in the search ----------

    // Black's only legal move is ...Kg8, after which Qb8 is mate.
    @Test
    void repeatedPositionIsScoredAsDraw() {
        Position root = fromFen("7k/7p/5K1P/8/8/8/8/1Q6 b - - 5 40");
        Position afterKg8 = makeMove(root, findMove(root, "h8g8"));
        Engine engine = new Engine();

        // No history: Black sees that it is getting mated.
        try (CaptureStdout capture = new CaptureStdout()) {
            engine.think(root, 60_000, 4);
            assertTrue(capture.getOutput().contains("score mate -1"), capture.getOutput());
        }

        // If the position after ...Kg8 already occurred in the game, reaching it again is a draw.
        try (CaptureStdout capture = new CaptureStdout()) {
            engine.think(root, 60_000, 4, List.of(computeHash(afterKg8)));
            assertTrue(capture.getOutput().contains("score cp 0"), capture.getOutput());
        }
    }

    // ---------- Transposition table ----------

    @Test
    void mateDistanceSurvivesTheTable() {
        // TODO (open-ended): write a test that FAILS if scoreToTT()/scoreFromTT()
        //       don't adjust mate scores by ply.
        //
        //       The bug only shows when a position stored at one ply is looked up
        //       at a DIFFERENT ply. Searching the same root again at increasing
        //       depths never does that (every position comes back at the ply it was
        //       stored at, so the error cancels out), so play the game forward:
        //
        //       Keep ONE Engine, so its transposition table survives between searches.
        //       Start from "r1b1kb1r/pppp1ppp/5q2/4n3/3KP3/2N3PN/PPP4P/R1BQ1B1R b kq - 0 1"
        //       (Black mates in 3). Search to depth 8, play the returned move, and
        //       repeat until the game ends. The reported scores must count down:
        //       "mate 3", "mate -2", "mate 2", "mate -1", "mate 1".
        //
        //       Then delete the two `if` lines in scoreToTT() on purpose and check
        //       that your test goes red.
        abort("TODO: write this test");
    }
}
