// Main.java — command-line entry point (given).
//
//   java -cp target/classes chess.Main                     UCI mode: what chess GUIs use (Chapter 8)
//   java -cp target/classes chess.Main show [fen]          print a position and its legal moves (Chapters 2-4)
//   java -cp target/classes chess.Main perft N [fen]       count leaf nodes to depth N (Chapter 4)
//   java -cp target/classes chess.Main divide N [fen]      perft split by root move, for debugging (Chapter 4)
//   java -cp target/classes chess.Main play [ms]           play against the engine in the terminal (Chapter 8)
package chess;

import java.util.List;

import static chess.Chess.*;
import static chess.Constants.START_FEN;

public class Main {
    public static void main(String[] args) {
        initZobrist();
        String mode = (args.length > 0) ? args[0] : "uci";

        if (mode.equals("show")) {
            Position pos = new Position();
            String fen = (args.length > 1) ? args[1] : START_FEN;
            if (!loadFen(pos, fen)) {
                System.out.println("Could not load FEN");
            }
            printBoard(pos);
            List<Move> moves = legalMoves(pos);
            StringBuilder sb = new StringBuilder();
            sb.append(moves.size()).append(" legal moves:");
            for (Move m : moves) {
                sb.append(' ').append(moveToString(m));
            }
            System.out.println(sb);
        } else if (mode.equals("perft") && args.length > 1) {
            Position pos = new Position();
            loadFen(pos, (args.length > 2) ? args[2] : START_FEN);
            int depth = Integer.parseInt(args[1]);
            long start = System.nanoTime();
            long nodes = perft(pos, depth);
            long ms = (System.nanoTime() - start) / 1_000_000L;
            System.out.println("Nodes: " + nodes + "  (" + ms + " ms)");
        } else if (mode.equals("divide") && args.length > 1) {
            Position pos = new Position();
            loadFen(pos, (args.length > 2) ? args[2] : START_FEN);
            divide(pos, Integer.parseInt(args[1]));
        } else if (mode.equals("play")) {
            int thinkMs = (args.length > 1) ? Integer.parseInt(args[1]) : 3000;
            playConsole(thinkMs);
        } else {
            uciLoop();
        }
    }
}
