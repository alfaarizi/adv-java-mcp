package hu.advjava.mcpsudoku;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class SudokuSolverTest {
    @Test
    public void exampleSudokus() {
        Arrays.stream(ExampleSudoku.values()).forEach(example -> {
            var board = SudokuSolver.deepCopy(example.getBoard());
            var solution = example.getSolution();

            // 1. check that the given board and sample solution are matching
            assertTrue(IntStream.range(0, 9).allMatch(r ->
                    IntStream.range(0, 9).allMatch(c ->
                            board[r][c] == 0 || board[r][c] == solution[r][c]
                    )), "board and solution should match at all non-zero positions for " + example.name());

            // 2. check that the given board is solvable
            var state = SudokuSolver.solve(board, false);
            assertEquals(SudokuSolver.State.SOLVED, state, "board should be solvable for " + example.name());

            // 3. check that the solution matches the given sample solution
            assertTrue(IntStream.range(0, 9).allMatch(r ->
                    IntStream.range(0, 9).allMatch(c ->
                            board[r][c] == solution[r][c]
                    )), "solved board should match sample solution for " + example.name());
        });
    }

    @Test
    public void deprecatedCount() {
        assertTrue(SudokuSolverDLX.countDeprecated() <= 8, "should have refactored at least 4 methods");
    }

}
