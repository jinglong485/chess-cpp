// Move.java — a move from one square to another, with optional promotion (given).
package chess;

import static chess.Constants.EMPTY;

public record Move(int from, int to, int promo) {
    /** Sentinel returned when no legal move exists (checkmate / stalemate). */
    public static final Move NULL_MOVE = new Move(0, 0, EMPTY);

    public Move(int from, int to) {
        this(from, to, EMPTY);
    }

    public boolean isNull() {
        return from == to;
    }
}
