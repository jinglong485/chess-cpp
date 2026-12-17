// Chapter 4 tests: perft against the published reference counts.
// Reference values: https://www.chessprogramming.org/Perft_Results
//
// Run fast tests:  mvn test -Dgroups=ch04
// Run slow tests:  mvn test -Dgroups=slow -DexcludedGroups=
package chess.ch04;

import chess.Position;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.stream.Stream;

import static chess.Chess.perft;
import static chess.TestHelpers.fromFen;
import static chess.TestHelpers.mirror;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assumptions.abort;

@Tag("ch04")
class PerftTest {

    private static final String START    = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1";
    private static final String KIWIPETE = "r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/2N2Q1p/PPPBBPPP/R3K2R w KQkq - 0 1";
    private static final String POS3     = "8/2p5/3p4/KP5r/1R3p1k/8/4P1P1/8 w - - 0 1";
    private static final String POS4     = "r3k2r/Pppp1ppp/1b3nbN/nP6/BBP1P3/q4N2/Pp1P2PP/R2Q1RK1 w kq - 0 1";
    private static final String POS5     = "rnbq1k1r/pp1Pbppp/2p5/8/2B5/8/PPP1NnPP/RNBQK2R w KQ - 1 8";

    // Fast cases: run on every build.
    static Stream<Arguments> quickCases() {
        return Stream.of(
                Arguments.of("Start", START, 1, 20L),
                Arguments.of("Start", START, 2, 400L),
                Arguments.of("Start", START, 3, 8902L),
                Arguments.of("Start", START, 4, 197281L),
                Arguments.of("Kiwipete", KIWIPETE, 1, 48L),
                Arguments.of("Kiwipete", KIWIPETE, 2, 2039L),
                Arguments.of("Kiwipete", KIWIPETE, 3, 97862L)
        );
    }

    @ParameterizedTest(name = "{0} depth {2}")
    @MethodSource("quickCases")
    void quickPerftMatchesReference(String name, String fen, int depth, long expectedNodes) {
        assertEquals(expectedNodes, perft(fromFen(fen), depth));
    }

    // TODO: add a second parameterized test for positions 3, 4 and 5, e.g.
    //
    //   static Stream<Arguments> morePositions() {
    //       return Stream.of(
    //           Arguments.of("Position3", POS3, 1, 14L),
    //           ...
    //       );
    //   }
    //
    //   @ParameterizedTest(name = "{0} depth {2}")
    //   @MethodSource("morePositions")
    //   void morePositionsMatchReference(String name, String fen, int depth, long expectedNodes) {
    //       assertEquals(expectedNodes, perft(fromFen(fen), depth));
    //   }
    //
    // Use depths 1-4 for Position 3 and depths 1-3 for Positions 4 and 5.
    // The node counts are in the tables in this chapter's README. Then delete
    // the placeholder test below.
    @Test
    void todoAddPositions3To5() {
        abort("TODO: add the Position 3, 4 and 5 perft cases");
    }

    // Slow cases: tagged "slow" and excluded by default in pom.xml.
    // Run with: mvn test -Dgroups=slow -DexcludedGroups=
    static Stream<Arguments> deepCases() {
        return Stream.of(
                Arguments.of("Start", START, 5, 4865609L),
                Arguments.of("Start", START, 6, 119060324L),
                Arguments.of("Kiwipete", KIWIPETE, 4, 4085603L),
                Arguments.of("Position3", POS3, 5, 674624L),
                Arguments.of("Position4", POS4, 4, 422333L),
                Arguments.of("Position5", POS5, 4, 2103487L)
        );
    }

    @Tag("slow")
    @ParameterizedTest(name = "Deep {0} depth {2}")
    @MethodSource("deepCases")
    void deepPerftMatchesReference(String name, String fen, int depth, long expectedNodes) {
        assertEquals(expectedNodes, perft(fromFen(fen), depth));
    }

    // A mirrored position (colors swapped, board flipped) has the same move tree,
    // so it needs no reference numbers. Great for catching "only Black is broken" bugs.
    static Stream<String> mirrorPositions() {
        return Stream.of(KIWIPETE, POS3, POS4, POS5);
    }

    @ParameterizedTest
    @MethodSource("mirrorPositions")
    void mirroredPositionHasSameNodeCount(String fen) {
        Position pos = fromFen(fen);
        assertEquals(perft(pos, 3), perft(mirror(pos), 3));
    }
}
