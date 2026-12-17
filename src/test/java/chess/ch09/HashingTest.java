// Chapter 9 tests: Zobrist hashing, repetition detection, transposition table,
// and checks that the table and pruning never change what the search reports.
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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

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

    // ---------- The table and pruning must not change the truth ----------
    //
    // A transposition table, null-move pruning and late move reductions make the
    // search faster. They must never make it report a mate that isn't there, or
    // hide one that is. These tests catch two classic Chapter 9 bugs that every
    // other test in the series misses:
    //
    //   - using a stored TT_LOWER / TT_UPPER bound as if it were an exact score
    //     (the probe must check ttFlag[slot]), and
    //   - trying a null move while in check (the `!check` condition).
    //
    // All the mate facts below were proven by exhaustive search. They hold at
    // every stage of this chapter, so these tests should stay green as you add
    // each feature. If one goes red, the feature you just added is the suspect.

    /** Runs a fixed-depth search with a fresh Engine and returns its info output. */
    private static String searchOutput(String fen, int depth) {
        try (CaptureStdout capture = new CaptureStdout()) {
            new Engine().think(fromFen(fen), 60_000, depth);
            return capture.getOutput();
        }
    }

    /** Every "score mate N" with N > 0 (a mate for the side to move) found in the output. */
    private static List<Integer> matesClaimed(String output) {
        List<Integer> mates = new ArrayList<>();
        Matcher m = Pattern.compile("score mate (\\d+)").matcher(output);
        while (m.find()) mates.add(Integer.parseInt(m.group(1)));
        return mates;
    }

    // Forced mates of a known length. In both, the defender is in check along the
    // mating lines, so a null move tried "in check" lets it pretend to pass and
    // escape, and the mate disappears.
    static Stream<Arguments> provenMates() {
        return Stream.of(
                Arguments.of("7Q/1k6/5Q2/8/8/6K1/5P2/1q6 w - - 0 63", 3),                          // mate in 3, not 2
                Arguments.of("3r1k1r/pp2Nppp/5q2/1PQ2N2/8/P1p5/2P3PP/4R1K1 w - - 0 31", 4)          // mate in 4, not 3
        );
    }

    @ParameterizedTest(name = "mate in {1}")
    @MethodSource("provenMates")
    void findsAProvenMateAtItsTrueDistance(String fen, int mateIn) {
        String output = searchOutput(fen, 5);
        assertTrue(output.contains("score mate " + mateIn), output);
        for (int n : matesClaimed(output)) {
            assertEquals(mateIn, n, () -> "claimed a mate in " + n + ", but it is a mate in " + mateIn + ":\n" + output);
        }
    }

    // White is better in both positions, but has no mate in 1 or 2. A table that
    // returns bounds as exact scores "finds" one anyway. The first assertion uses
    // Chapter 6's alphaBeta, which has no table and no pruning, as the referee:
    // a depth-4 search sees every mate that ends within 2 of our moves.
    @ParameterizedTest
    @ValueSource(strings = {
            "4k3/6p1/6P1/1p1Q3P/8/8/2P2P1K/1q6 w - - 1 53",
            "3r2k1/6p1/6Qp/2p5/P2p2N1/2q5/7P/4rRK1 w - - 0 40"
    })
    void neverReportsAMateThatIsNotThere(String fen) {
        assertTrue(alphaBeta(fromFen(fen), 4, -INF, INF, 0) < MATE - MAX_PLY, "exact search: no mate in 2 here");
        String output = searchOutput(fen, 5);
        for (int n : matesClaimed(output)) {
            assertTrue(n > 2, () -> "claimed a mate in " + n + " that does not exist:\n" + output);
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
