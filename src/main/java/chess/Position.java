// Position.java — the full state of a chess position (given).
package chess;

import java.util.Arrays;

import static chess.Constants.EMPTY;
import static chess.Constants.WHITE;

public class Position {
    public int[] board = new int[64];
    public int side = WHITE;
    public int castling = 0;    // bit flags: CASTLE_WK | CASTLE_WQ | ...
    public int ep = -1;         // en passant target square, or -1
    public int halfmove = 0;
    public int fullmove = 1;

    public Position() {}

    public Position(Position other) {
        System.arraycopy(other.board, 0, this.board, 0, 64);
        this.side = other.side;
        this.castling = other.castling;
        this.ep = other.ep;
        this.halfmove = other.halfmove;
        this.fullmove = other.fullmove;
    }

    /** Returns an independent deep copy of this position (used for copy-make). */
    public Position copy() {
        return new Position(this);
    }

    /** Resets every field to an empty board, White to move, no rights, clocks at 0/1. */
    public void reset() {
        Arrays.fill(board, EMPTY);
        side = WHITE;
        castling = 0;
        ep = -1;
        halfmove = 0;
        fullmove = 1;
    }
}
