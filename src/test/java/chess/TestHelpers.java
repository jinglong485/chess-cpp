// TestHelpers.java — small helpers shared by every chapter's tests (given).
package chess;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import static chess.Chess.*;
import static chess.Constants.*;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

public final class TestHelpers {
    private TestHelpers() {}

    /** Load a FEN, failing the current test if it doesn't parse. */
    public static Position fromFen(String fen) {
        Position pos = new Position();
        assertTrue(loadFen(pos, fen), "Could not parse FEN: " + fen);
        return pos;
    }

    /** The piece on a square given by name, e.g. pieceAt(pos, "e1") == KING. */
    public static int pieceAt(Position pos, String square) {
        int sq = parseSquare(square);
        if (sq < 0 || sq > 63) {
            fail("parseSquare(\"" + square + "\") returned " + sq);
            return EMPTY;
        }
        return pos.board[sq];
    }

    public static boolean containsMove(List<Move> moves, String text) {
        for (Move m : moves) {
            if (moveToString(m).equals(text)) return true;
        }
        return false;
    }

    /** All moves in the list that start on the given square. */
    public static List<Move> movesFrom(List<Move> moves, String square) {
        int fromSq = parseSquare(square);
        List<Move> result = new ArrayList<>();
        for (Move m : moves) {
            if (m.from() == fromSq) result.add(m);
        }
        return result;
    }

    /** Pseudo-legal moves (Chapter 3). */
    public static List<Move> pseudoMoves(Position pos) {
        return pseudoMoves(pos, false);
    }

    public static List<Move> pseudoMoves(Position pos, boolean capturesOnly) {
        List<Move> moves = new ArrayList<>();
        generateMoves(pos, moves, capturesOnly);
        return moves;
    }

    /** Find a legal move by its text, failing the test if it isn't legal (Chapter 4). */
    public static Move findMove(Position pos, String text) {
        for (Move m : legalMoves(pos)) {
            if (moveToString(m).equals(text)) return m;
        }
        fail("Move " + text + " is not legal here");
        return Move.NULL_MOVE;
    }

    /** Play a sequence of moves such as "e2e4 e7e5 g1f3" (Chapter 4). */
    public static Position playMoves(Position pos, String moves) {
        Position current = pos;
        for (String text : moves.trim().split("\\s+")) {
            if (!text.isEmpty()) {
                current = makeMove(current, findMove(current, text));
            }
        }
        return current;
    }

    /**
     * Flip the board vertically and swap the colors. A correct engine treats
     * both versions identically: same perft counts, same evaluation for the
     * side to move.
     */
    public static Position mirror(Position pos) {
        Position m = pos.copy();
        for (int sq = 0; sq < 64; sq++) {
            m.board[makeSquare(fileOf(sq), 7 - rankOf(sq))] = -pos.board[sq];
        }
        m.side = -pos.side;
        m.castling = ((pos.castling & 3) << 2) | ((pos.castling >> 2) & 3);
        m.ep = (pos.ep == -1) ? -1 : makeSquare(fileOf(pos.ep), 7 - rankOf(pos.ep));
        return m;
    }

    /** While open in a try-with-resources block, everything printed to System.out goes into a string. */
    public static class CaptureStdout implements AutoCloseable {
        private final PrintStream original;
        private final ByteArrayOutputStream buffer = new ByteArrayOutputStream();

        public CaptureStdout() {
            this.original = System.out;
            System.setOut(new PrintStream(buffer, true, StandardCharsets.UTF_8));
        }

        public String getOutput() {
            return buffer.toString(StandardCharsets.UTF_8);
        }

        @Override
        public void close() {
            System.setOut(original);
        }
    }
}
