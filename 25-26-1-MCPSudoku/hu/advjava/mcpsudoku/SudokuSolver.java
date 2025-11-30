package hu.advjava.mcpsudoku;

import java.io.*;
import java.util.*;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

public class SudokuSolver {
	public static enum Difficulty {
		NONE(39, 81),
		EASY(36, 38),
		MEDIUM(33, 35),
		HARD(29, 32),
		EXPERT(26, 28),
		MASTER(23, 25),
		EXTREME(17, 22),
		IMPOSSIBLE(0, 16);

		//TODO: add parameters, constructor, getters
		private final long minNum;
		private final long maxNum;

		Difficulty(long minNum, long maxNum) {
			this.minNum = minNum;
			this.maxNum = maxNum;
		}

		public long getMinNum() { return minNum; }
		public long getMaxNum() { return maxNum; }

		public static Difficulty stringToDifficulty(String difficulty) { //TODO
			return Arrays.stream(values())
					.filter(d -> d.name().equalsIgnoreCase(difficulty))
					.findFirst()
					.orElseThrow(NoSuchElementException::new);
		}

		public static Difficulty numToDifficulty(long num) { //TODO
			return Arrays.stream(values())
					.filter(d -> num >= d.minNum && num <= d.maxNum)
					.findFirst()
					.orElse(NONE);
		}
	}

	public static enum State {
		SOLVED(-1),
		INVALID(0),
		SOLVEDUNIQUE(1),
		SOLVEDTWO(2),
		SOLVEDTHREE(3),
		SOLVEDMANY(Integer.MAX_VALUE);

		//TODO: add parameters, constructor, getters
		private final long value;

		State(long value) {
			this.value = value;
		}

		public long getValue() { return value; }

		public static State stateFromSols(long sols) { //TODO
			return sols < 0 ? SOLVED : switch ((int)sols) {
				case 0 -> INVALID;
				case 1 -> SOLVEDUNIQUE;
				case 2 -> SOLVEDTWO;
				case 3 -> SOLVEDTHREE;
				default -> SOLVEDMANY;
			};
		}
	}

	/** Defensive deep copy to avoid aliasing */
    public static int[][] deepCopy(int[][] src) { //TODO
		return Arrays.stream(src)
				.map(row -> Arrays.copyOf(row, row.length))
				.toArray(int[][]::new);
    }

    /**
     * Load a Sudoku board from a file (.txt = text, .sud = binary)
     */
    public static int[][] load(File file) throws IOException, ClassNotFoundException { //TODO
		if (file.getName().endsWith(".sud")) {
			// binary format
			try (var ois = new ObjectInputStream(new FileInputStream(file))) {
				return (int[][])ois.readObject();
			}
		} else {
			// text format
			try (var br = new BufferedReader(new FileReader(file))) {
				var board = br.lines()
						.map(line -> Arrays.stream(line.split("\\s+"))
								.filter(s -> !s.isEmpty())
								.mapToInt(Integer::parseInt)
								.toArray()
						).toArray(int[][]::new);
				// validate it, so that it is exactly 9x9, each value 0-9
				if (board.length != 9
						|| Arrays.stream(board).anyMatch(row -> row.length != 9
						|| IntStream.of(row).anyMatch(v -> v < 0 || v > 9))
				) {
					throw new IOException("invalid board format");
				}
				return board;
			}
		}
    }

    /**
     * Save a Sudoku board to a file (.txt = text, .sud = binary)
     */
    public static void save(File file, int[][] board) throws IOException { //TODO
		if (file.getName().endsWith(".sud")) {
			// binary format
			try (var oos = new ObjectOutputStream(new FileOutputStream(file))) {
				oos.writeObject(board);
			}
		} else {
			// text format
			try (var bw = new BufferedWriter(new FileWriter(file))) {
				Arrays.stream(board).forEach(row -> {
					try {
						bw.write(Arrays.stream(row)
								.mapToObj(String::valueOf)
								.collect(Collectors.joining(" "))
						);
						bw.newLine();
					} catch (IOException e) {
						throw new UncheckedIOException(e); // wrap checked exception for lambda
					}
				});
			}
		}
    }

    public static long countFilledCells(int[][] board) { //TODO
		return Arrays.stream(board)
				.flatMapToInt(Arrays::stream)
				.filter(cell -> cell != 0)
				.count();
    }

    public static <T> T findContent(Supplier<Optional<T>> lambda) { // TODO
		return Stream.generate(lambda)
				.filter(Optional::isPresent)
				.map(Optional::get)
				.findFirst()
				.orElseThrow();
    }

    public static int[][] generate(String difficulty) {
    	try {
    		var diff = Difficulty.stringToDifficulty(difficulty);
	    	var ssdlx = new SudokuSolverDLX(true);

	    	return findContent(() ->  maybeGenerateBoard(diff, ssdlx));
    	} catch (Exception e) { return new int[9][9]; }
    }

    private static Optional<int[][]> maybeGenerateBoard(Difficulty diff, SudokuSolverDLX ssdlx) { // TODO
		// 1. create empty board, fill with random complete solution
		var board = new int[9][9];
		ssdlx.solve(board);
		var solution = deepCopy(board);

		// 2. create all possible cell indices in random order
		var cells = IntStream.range(0, 81).boxed().collect(Collectors.toList());
		Collections.shuffle(cells);
		var it = cells.iterator();

		// 3. make a stream using iterate
		var result = Stream.iterate(
				deepCopy(board),
				b -> it.hasNext(),
				b -> {
					int cellIdx = it.next();
					int row = cellIdx / 9, col = cellIdx % 9;

					b[row][col] = 0;
					int original = solution[row][col];
					// check if still uniquely solvable
					if (ssdlx.countSolutions(b, 2) != 1) {
						b[row][col] = original; // put it back
					}

					return b;
				}
		).limit(81).reduce((first, last) -> last).orElse(board);

		// 4. check if the board matches the expected difficulty
		long filledCells = countFilledCells(result);
		return (filledCells >= diff.getMinNum() && filledCells <= diff.getMaxNum())
				? Optional.of(result)
				: Optional.empty();
	}

	public static State solveCount(int[][] board) {
    	return State.stateFromSols(new SudokuSolverDLX(false).countSolutions(board, 4L));
    }

    record Remaining(int cellIdx, Iterator<Integer> digits) {}

	public static State solve(int[][] board, boolean randomize) {

		// TODO [0,0], [0,1], ..., [8,8] as a modifiable list
		// in random order if `randomize` is on
		var cells = IntStream.range(0, 81)
				.filter(i -> board[i/9][i%9] == 0) // collect all empty cells containing 0
				.mapToObj(i -> new int[]{i/9, i%9})
				.collect(Collectors.toList());
		if (randomize) Collections.shuffle(cells);

		// 1,...,9 as a list; in random order if `randomize` is on
		var digits = IntStream.rangeClosed(1, 9) // create digits 1-9
				.boxed()
				.collect(Collectors.toList());

		// Trivial case: no blanks → already solved
        if (cells.isEmpty()) return State.SOLVED;

        var stack = new Stack<Remaining>();
        stack.add(new Remaining(0, digits.iterator()));

		return findContent(() -> maybeSolve(board, cells, digits, stack));
	}

    private static Optional<State> maybeSolve(int[][] board, List<int[]> cells, List<Integer> digits, Stack<Remaining> stack) { // TODO
		// 1. if stack is empty, we have failed
		if (stack.isEmpty()) return Optional.of(State.INVALID);

		var top = stack.peek();

		// 2. if we're out of values (tried all digits), we backtrack
		if (!top.digits.hasNext()) {
			stack.pop();
			var cell = cells.get(top.cellIdx);
			board[cell[0]][cell[1]] = 0;
			return Optional.empty(); // result undecided
		}

		// 3. try next digit
		int num = top.digits.next();
		var cell = cells.get(top.cellIdx);
		int row = cell[0], col = cell[1];

		// 4. check if we can place this digit safely
		if (!isSafe(board, row, col, num)) {
			return Optional.empty(); // result undecided
		}

		// 5. place the digit
		board[row][col] = num;
		// check if this was the last cell
		if (top.cellIdx == cells.size() - 1) {
			return Optional.of(State.SOLVED); // yay, solved:)
		}

		// 6. move to next cell
		stack.push(new Remaining(top.cellIdx + 1, digits.iterator()));
		return Optional.empty(); // result undecided
	}

    private static boolean isSafe(int[][] board, int row, int col, int num) { //TODO
		return IntStream.range(0, 9)
				.noneMatch(i -> board[row][i] == num
						|| board[i][col] == num
						|| board[row - row%3 + i/3][col - col%3 + i%3] == num
				);
    }
}
