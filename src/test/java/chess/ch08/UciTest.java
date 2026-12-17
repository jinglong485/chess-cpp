// Chapter 8 tests: parseMove() and the UCI loop.
//
// runUci() feeds text to uciLoop() through a redirected System.in and
// captures what it prints to System.out, without changing uciLoop() at all.
//
// Tests marked TODO are yours to write. Remove the abort(...) line once done.
//
// Run:  mvn test -Dgroups=ch08
package chess.ch08;

import chess.Move;
import chess.Position;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import static chess.Chess.*;
import static chess.Constants.*;
import static chess.TestHelpers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.abort;

@Tag("ch08")
class UciTest {

    // ---------- parseMove ----------

    @Test
    void parseMoveAcceptsLegalMoves() {
        Position pos = fromFen(START_FEN);
        Move m = parseMove(pos, "e2e4");
        assertNotNull(m);
        assertEquals(parseSquare("e2"), m.from());
        assertEquals(parseSquare("e4"), m.to());
    }

    @Test
    void parseMoveIgnoresCase() {
        // TODO: parseMove(startPosition, "G1F3") must return a non-null Move.
        abort("TODO: write this test");
    }

    @Test
    void parseMoveRejectsIllegalAndGarbage() {
        Position pos = fromFen(START_FEN);
        assertNull(parseMove(pos, "e2e5"));
        assertNull(parseMove(pos, "e7e5"));   // Black's move, but White to play
        assertNull(parseMove(pos, "hello"));
        assertNull(parseMove(pos, ""));
    }

    @Test
    void parseMovePromotionDefaultsToQueen() {
        // TODO: in "4k3/1P6/8/8/8/8/8/4K3 w - - 0 1":
        //       "b7b8"  parses with m.promo() == QUEEN,
        //       "b7b8n" parses with m.promo() == KNIGHT.
        //       Use assertNotNull() before checking m.promo().
        abort("TODO: write this test");
    }

    // ---------- The UCI loop ----------

    private static String runUci(String input) {
        InputStream oldIn = System.in;
        System.setIn(new ByteArrayInputStream(input.getBytes(StandardCharsets.UTF_8)));
        try (CaptureStdout out = new CaptureStdout()) {
            uciLoop();
            return out.getOutput();
        } finally {
            System.setIn(oldIn);
        }
    }

    /** Returns the move after the last "bestmove", or "" if there is none. */
    private static String lastBestMove(String output) {
        int at = output.lastIndexOf("bestmove ");
        if (at == -1) return "";
        String rest = output.substring(at + 9).trim();
        String[] tokens = rest.split("\\s+");
        return tokens.length > 0 ? tokens[0] : "";
    }

    @Test
    void uciHandshake() {
        String out = runUci("uci\nisready\nquit\n");
        assertTrue(out.contains("id name"), out);
        assertTrue(out.contains("uciok"), out);
        assertTrue(out.contains("readyok"), out);
    }

    @Test
    void uciStartposWithMoves() {
        // TODO: send "position startpos moves e2e4 e7e5\ngo depth 3\nquit\n".
        //       The bestmove must be legal in the position after 1.e4 e5
        //       (build it with playMoves(fromFen(START_FEN), "e2e4 e7e5")).
        abort("TODO: write this test");
    }

    @Test
    void uciFenPosition() {
        String out = runUci("position fen 6k1/5ppp/8/8/8/8/5PPP/3R2K1 w - - 0 1\ngo depth 3\nquit\n");
        assertEquals("d1d8", lastBestMove(out));
    }

    @Test
    void uciFenPositionWithMoves() {
        // TODO: send "position fen 6k1/5ppp/8/8/8/8/5PPP/3R2K1 b - - 0 1 moves g8f8"
        //       then "go depth 2". The move g8f8 must be applied before searching,
        //       so the bestmove must be legal for WHITE in the position after ...Kf8.
        abort("TODO: write this test");
    }

    @Test
    void uciGoWithClockTimes() {
        String out = runUci("position startpos\ngo wtime 1000 btime 1000 winc 0 binc 0\nquit\n");
        assertFalse(lastBestMove(out).isEmpty(), out);
    }

    @Test
    void uciNoLegalMovesGivesNullMove() {
        // TODO: for the stalemate "7k/5Q2/6K1/8/8/8/8/8 b - - 0 1" and "go depth 2",
        //       the engine must answer "bestmove 0000".
        abort("TODO: write this test");
    }
}
