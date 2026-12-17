// Engine.java — YOUR search engine class (Chapters 7 and 9).
//
// The timer, node counter and stop flag are given so the class compiles from
// day one. Implement think(), quiescence() and negamax() in Chapter 7.
// Chapter 9 asks you to add a transposition table, repetition history,
// killer moves and pruning here.
package chess;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static chess.Chess.*;
import static chess.Constants.*;

public class Engine {
    private long startTimeNanos;
    private long timeLimitMs = 0;
    private boolean stopped = false;
    private long nodes = 0;

    public Move think(Position root, int timeLimitMs) {
        return think(root, timeLimitMs, MAX_PLY, List.of());
    }

    public Move think(Position root, int timeLimitMs, int maxDepth) {
        return think(root, timeLimitMs, maxDepth, List.of());
    }

    // gameHistory holds the hashes of earlier positions in the game.
    // It is unused until Chapter 9 (repetition detection).
    public Move think(Position root, int timeLimitMs, int maxDepth, List<Long> gameHistory) {
        return Move.NULL_MOVE; // TODO (Chapter 7)
    }

    private long elapsedMs() {
        return (System.nanoTime() - startTimeNanos) / 1_000_000L;
    }

    private void checkTime() {
        if ((nodes & 2047) == 0 && elapsedMs() >= timeLimitMs) {
            stopped = true;
        }
    }

    private int quiescence(Position pos, int alpha, int beta, int ply) {
        return 0; // TODO (Chapter 7)
    }

    private int negamax(Position pos, int depth, int alpha, int beta, int ply) {
        return 0; // TODO (Chapter 7)
    }
}
