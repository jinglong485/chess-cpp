// Constants.java — piece codes, flags, search constants and square helpers (given).
//
// This file is given to you so that your engine code and every chapter's tests
// agree on names and values from day one.
package chess;

public final class Constants {
    private Constants() {}

    // ===================================================================
    // Chapter 2: board representation
    // ===================================================================
    public static final int EMPTY  = 0;
    public static final int PAWN   = 1;
    public static final int KNIGHT = 2;
    public static final int BISHOP = 3;
    public static final int ROOK   = 4;
    public static final int QUEEN  = 5;
    public static final int KING   = 6;

    public static final int WHITE = 1;
    public static final int BLACK = -1;

    public static final int CASTLE_WK = 1;
    public static final int CASTLE_WQ = 2;
    public static final int CASTLE_BK = 4;
    public static final int CASTLE_BQ = 8;

    public static final String START_FEN =
            "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1";

    public static int fileOf(int sq) {
        return sq & 7;
    }

    public static int rankOf(int sq) {
        return sq >> 3;
    }

    public static int makeSquare(int file, int rank) {
        return rank * 8 + file;
    }

    public static boolean onBoard(int file, int rank) {
        return file >= 0 && file < 8 && rank >= 0 && rank < 8;
    }

    // ===================================================================
    // Chapter 5: evaluation
    // ===================================================================
    public static final int[] PIECE_VALUE = {0, 100, 320, 330, 500, 900, 0};

    // ===================================================================
    // Chapter 6: minimax and alpha-beta
    // ===================================================================
    public static final int INF  = 1_000_000;
    public static final int MATE = 100_000;

    // ===================================================================
    // Chapter 7: search improvements
    // ===================================================================
    public static final int MAX_PLY = 64;
}
