package com.smug.solverprototype;

import com.smug.solverprototype.dataset.DatasetException;
import com.smug.solverprototype.dataset.DatasetLoader;
import com.smug.solverprototype.domain.TimetableSolution;
import com.smug.solverprototype.output.GridPrinter;
import com.smug.solverprototype.solver.SolverRunner;

import java.nio.file.Path;
import java.time.Duration;

public final class PrototypeMain {

    private static final String DEFAULT_DATASET = "/dataset.json";
    private static final int DEFAULT_SMOKE_SECONDS = 2;

    private PrototypeMain() {
    }

    public static void main(String[] args) {
        Path datasetPath = null;
        Integer seconds = null;
        try {
            for (int i = 0; i < args.length; i++) {
                switch (args[i]) {
                    case "--dataset" -> {
                        if (i + 1 >= args.length) {
                            throw new IllegalArgumentException("--dataset requires a path");
                        }
                        datasetPath = Path.of(args[++i]);
                    }
                    case "--seconds" -> {
                        if (i + 1 >= args.length) {
                            throw new IllegalArgumentException("--seconds requires a number");
                        }
                        seconds = Integer.parseInt(args[++i]);
                        if (seconds < 1 || seconds > 120) {
                            throw new IllegalArgumentException("--seconds must be between 1 and 120");
                        }
                    }
                    case "--help", "-h" -> {
                        printUsage();
                        return;
                    }
                    default -> throw new IllegalArgumentException("Unknown argument: " + args[i]);
                }
            }
        } catch (IllegalArgumentException e) {
            System.err.println("ERROR: " + e.getMessage());
            printUsage();
            System.exit(2);
            return;
        }

        int smokeSeconds = seconds == null ? DEFAULT_SMOKE_SECONDS : seconds;
        try {
            TimetableSolution problem = datasetPath == null
                    ? DatasetLoader.loadFromClasspath(DEFAULT_DATASET)
                    : DatasetLoader.load(datasetPath);

            System.out.println("=== P0-1 Timefold prototype (throwaway; independent of the main app) ===");
            System.out.println("Prototype version: " + VersionInfo.prototypeVersion());
            System.out.println("Timefold Solver: " + VersionInfo.timefoldVersion());
            System.out.println("Java runtime: " + System.getProperty("java.version")
                    + " (" + System.getProperty("java.vendor") + ")");
            System.out.println("Java compile target: 21");
            System.out.println("Dataset: " + (datasetPath == null ? "classpath:" + DEFAULT_DATASET : datasetPath.toAbsolutePath()));
            System.out.println();

            GridPrinter.printDatasetSummary(problem, System.out);
            System.out.println();
            System.out.println("Running Timefold smoke solve for " + smokeSeconds
                    + " s (P0-1 placeholder only fills both variables; no Section 7.3 hard/soft rule is enforced until P0-2).");

            SolverRunner.SolveResult result = SolverRunner.solve(problem, Duration.ofSeconds(smokeSeconds));
            GridPrinter.printResultSummary(result.solution(), result.elapsed(), System.out);
            GridPrinter.printTimetableGrids(result.solution(), System.out);
        } catch (DatasetException e) {
            System.err.println("DATASET ERROR: " + e.getMessage());
            System.exit(1);
        } catch (RuntimeException e) {
            System.err.println("PROTOTYPE ERROR: " + e.getClass().getSimpleName() + ": " + e.getMessage());
            e.printStackTrace(System.err);
            System.exit(1);
        }
    }

    private static void printUsage() {
        System.out.println("Usage: PrototypeMain [--dataset <path>] [--seconds <1-120>]");
        System.out.println("  --dataset  JSON dataset file (default: classpath:/dataset.json)");
        System.out.println("  --seconds  smoke solve time limit in seconds (default: " + DEFAULT_SMOKE_SECONDS + ")");
        System.out.println("  --help     show this message");
    }
}
