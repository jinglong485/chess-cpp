// Chess.java — YOUR engine functions.
//
// Every method below is a placeholder that returns a dummy value, so the
// project compiles from day one. Work through the chapters and replace each
// placeholder with a real implementation. Each chapter's tests turn green
// as you go.
//
// You will also add private helper methods and tables here (for example
// generatePawnMoves or the piece-square tables).
package chess;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;

import static chess.Constants.*;

public final class Chess {
    private Chess() {}

    // ===================================================================
    // Chapter 2: board representation
    // ===================================================================
    public static String squareName(int sq) { return ""; }                       // TODO
    public static int parseSquare(String s) { return -1; }                       // TODO
    public static String moveToString(Move m) { return ""; }                     // TODO
    public static boolean loadFen(Position pos, String fen) { return false; }    // TODO
    public static void printBoard(Position pos) {}                               // TODO

    // ===================================================================
    // Chapter 3: move generation
    // ===================================================================
    public static boolean isAttacked(Position pos, int sq, int by) { return false; }  // TODO
    public static int findKing(Position pos, int color) { return -1; }                // TODO
    public static boolean inCheck(Position pos, int color) { return false; }          // TODO

    public static void generateMoves(Position pos, List<Move> moves) {
        generateMoves(pos, moves, false);
    }

    public static void generateMoves(Position pos, List<Move> moves, boolean capturesOnly) {} // TODO

    // ===================================================================
    // Chapter 4: making moves and perft
    // ===================================================================
    public static Position makeMove(Position pos, Move m) { return pos.copy(); } // TODO
    public static List<Move> legalMoves(Position pos) { return List.of(); }      // TODO
    public static long perft(Position pos, int depth) { return 0; }              // TODO
    public static void divide(Position pos, int depth) {}                        // TODO

    // ===================================================================
    // Chapter 5: evaluation
    // ===================================================================
    public static int evaluate(Position pos) { return 0; }                       // TODO

    // ===================================================================
    // Chapter 6: minimax and alpha-beta (replaced by Engine in Chapter 7)
    // ===================================================================
    public static int negamax(Position pos, int depth, int ply) { return 0; }    // TODO
    public static int alphaBeta(Position pos, int depth, int alpha, int beta,
                                int ply) { return 0; }                           // TODO
    public static Move searchRoot(Position pos, int depth) { return Move.NULL_MOVE; } // TODO

    // ===================================================================
    // Chapter 7: search helpers
    // ===================================================================
    public static int moveScore(Position pos, Move m) { return 0; }              // TODO
    public static void orderMoves(Position pos, List<Move> moves) {}             // TODO
    public static String formatScore(int score) { return ""; }                   // TODO

    // ===================================================================
    // Chapter 8: console play and UCI
    // ===================================================================
    public static Move parseMove(Position pos, String text) { return null; }     // TODO
    public static void playConsole(int thinkMs) {}                               // TODO
    public static void uciLoop() {}                                              // TODO

    // ===================================================================
    // Chapter 9: Zobrist hashing
    // ===================================================================
    public static void initZobrist() {}                                          // TODO
    public static long computeHash(Position pos) { return 0; }                   // TODO
}
