package com.smug.solverprototype;

import com.smug.solverprototype.dataset.DatasetException;
import com.smug.solverprototype.dataset.DatasetLoader;
import com.smug.solverprototype.dataset.FictionalDatasets;
import com.smug.solverprototype.domain.SolverSettings;
import com.smug.solverprototype.domain.TimetableSolution;
import com.smug.solverprototype.output.GridPrinter;
import com.smug.solverprototype.output.HtmlReportExporter;
import com.smug.solverprototype.scoring.ScoreEvaluator;
import com.smug.solverprototype.solver.BenchmarkRunner;
import com.smug.solverprototype.solver.SolverRunner;
import com.smug.solverprototype.validation.UnplacedReasonAnalyzer;

import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;

public final class PrototypeMain {

    private static final String DEFAULT_SCENARIO = FictionalDatasets.TWO_CLASS;
    private static final int DEFAULT_SMOKE_SECONDS = 2;
    private static final int DEFAULT_BENCHMARK_SECONDS = 600;
    private static final int MAX_NORMAL_SECONDS = 120;
    private static final int MAX_BENCHMARK_SECONDS = 600;
    private static final List<Integer> DEFAULT_CHECKPOINT_SECONDS = List.of(30, 120, 600);

    private PrototypeMain() {
    }

    public static void main(String[] args) {
        Path datasetPath = null;
        String scenarioName = null;
        Integer seconds = null;
        Long seed = 0L;
        List<Long> weightOverride = null;
        Integer weeklyLimitOverride = null;
        boolean benchmark = false;
        boolean noGrid = false;
        Path htmlPath = null;
        List<Integer> checkpointSeconds = null;

        try {
            for (int i = 0; i < args.length; i++) {
                switch (args[i]) {
                    case "--dataset" -> {
                        if (i + 1 >= args.length) {
                            throw new IllegalArgumentException("--dataset requires a path");
                        }
                        datasetPath = Path.of(args[++i]);
                    }
                    case "--scenario" -> {
                        if (i + 1 >= args.length) {
                            throw new IllegalArgumentException("--scenario requires a name");
                        }
                        scenarioName = args[++i];
                    }
                    case "--seconds" -> {
                        if (i + 1 >= args.length) {
                            throw new IllegalArgumentException("--seconds requires a number");
                        }
                        seconds = Integer.parseInt(args[++i]);
                    }
                    case "--seed" -> {
                        if (i + 1 >= args.length) {
                            throw new IllegalArgumentException("--seed requires a number");
                        }
                        seed = Long.parseLong(args[++i]);
                    }
                    case "--weights" -> {
                        if (i + 1 >= args.length) {
                            throw new IllegalArgumentException(
                                    "--weights requires four comma-separated positive integers: class,teacher,heavy,spread");
                        }
                        weightOverride = parseWeights(args[++i]);
                    }
                    case "--weekly-limit" -> {
                        if (i + 1 >= args.length) {
                            throw new IllegalArgumentException("--weekly-limit requires a number of periods");
                        }
                        int limit;
                        try {
                            limit = Integer.parseInt(args[++i]);
                        } catch (NumberFormatException e) {
                            throw new IllegalArgumentException("Invalid --weekly-limit value");
                        }
                        if (limit < 1 || limit > 35) {
                            throw new IllegalArgumentException(
                                    "--weekly-limit must be between 1 and 35 periods per week");
                        }
                        weeklyLimitOverride = limit;
                    }
                    case "--benchmark" -> benchmark = true;
                    case "--no-grid" -> noGrid = true;
                    case "--html" -> {
                        if (i + 1 >= args.length) {
                            throw new IllegalArgumentException("--html requires a file path");
                        }
                        htmlPath = Path.of(args[++i]);
                        if (htmlPath.toString().isBlank()) {
                            throw new IllegalArgumentException("--html requires a non-blank file path");
                        }
                    }
                    case "--checkpoints" -> {
                        if (i + 1 >= args.length) {
                            throw new IllegalArgumentException(
                                    "--checkpoints requires comma-separated seconds, for example 30,120,600");
                        }
                        checkpointSeconds = parseCheckpoints(args[++i]);
                    }
                    case "--help", "-h" -> {
                        printUsage();
                        return;
                    }
                    default -> throw new IllegalArgumentException("Unknown argument: " + args[i]);
                }
            }

            if (datasetPath != null && scenarioName != null) {
                throw new IllegalArgumentException("Use either --dataset or --scenario, not both");
            }
            if (!benchmark && checkpointSeconds != null) {
                throw new IllegalArgumentException("--checkpoints is only valid with --benchmark");
            }
            if (scenarioName != null && !isKnownScenario(scenarioName)) {
                throw new IllegalArgumentException("Unknown scenario '" + scenarioName + "'. Use one of: "
                        + FictionalDatasets.TWO_CLASS + ", " + FictionalDatasets.FOUR_CLASS + ", "
                        + FictionalDatasets.TWENTY_CLASS + ", " + FictionalDatasets.IMPOSSIBLE_DAILY_LIMIT);
            }

            int effectiveSeconds;
            if (benchmark) {
                effectiveSeconds = seconds == null ? DEFAULT_BENCHMARK_SECONDS : seconds;
                if (effectiveSeconds < 1 || effectiveSeconds > MAX_BENCHMARK_SECONDS) {
                    throw new IllegalArgumentException("--seconds must be between 1 and " + MAX_BENCHMARK_SECONDS + " in benchmark mode");
                }
                if (checkpointSeconds == null) {
                    checkpointSeconds = new ArrayList<>();
                    for (int candidate : DEFAULT_CHECKPOINT_SECONDS) {
                        if (candidate <= effectiveSeconds) {
                            checkpointSeconds.add(candidate);
                        }
                    }
                    if (checkpointSeconds.isEmpty()) {
                        checkpointSeconds.add(effectiveSeconds);
                    }
                } else {
                    for (int checkpoint : checkpointSeconds) {
                        if (checkpoint > effectiveSeconds) {
                            throw new IllegalArgumentException(
                                    "Checkpoint " + checkpoint + " s exceeds the solve budget " + effectiveSeconds + " s");
                        }
                    }
                }
            } else {
                effectiveSeconds = seconds == null ? DEFAULT_SMOKE_SECONDS : seconds;
                if (effectiveSeconds < 1 || effectiveSeconds > MAX_NORMAL_SECONDS) {
                    throw new IllegalArgumentException("--seconds must be between 1 and " + MAX_NORMAL_SECONDS
                            + " for a normal solve (use --benchmark for up to " + MAX_BENCHMARK_SECONDS + " s experiments)");
                }
            }

            TimetableSolution problem;
            String datasetLabel;
            if (datasetPath != null) {
                problem = DatasetLoader.load(datasetPath);
                datasetLabel = datasetPath.toAbsolutePath().toString();
            } else {
                String effectiveScenario = scenarioName == null ? DEFAULT_SCENARIO : scenarioName;
                problem = FictionalDatasets.byName(effectiveScenario);
                datasetLabel = "scenario:" + effectiveScenario;
            }
            if (weightOverride != null) {
                SolverSettings base = problem.getSolverSettings();
                problem.setSolverSettings(base.withWeights(
                        weightOverride.get(0),
                        weightOverride.get(1),
                        weightOverride.get(2),
                        weightOverride.get(3)
                ));
            }
            if (weeklyLimitOverride != null) {
                SolverSettings base = problem.getSolverSettings();
                problem.setSolverSettings(base.withWeeklyHoursLimit(weeklyLimitOverride));
            }

            System.out.println("=== P0-2 Timefold prototype (throwaway; independent of the main app) ===");
            System.out.println("Prototype version: " + VersionInfo.prototypeVersion());
            System.out.println("Timefold Solver: " + VersionInfo.timefoldVersion());
            System.out.println("Java runtime: " + System.getProperty("java.version")
                    + " (" + System.getProperty("java.vendor") + ")");
            System.out.println("Java compile target: 21");
            System.out.println("Dataset: " + datasetLabel);
            System.out.println();

            GridPrinter.printDatasetSummary(problem, System.out);
            System.out.println();

            if (benchmark) {
                List<Duration> checkpoints = new ArrayList<>();
                for (int checkpoint : checkpointSeconds) {
                    checkpoints.add(Duration.ofSeconds(checkpoint));
                }
                System.out.println("Running P0-2 benchmark for " + effectiveSeconds + " s (seed " + seed
                        + ", checkpoints " + checkpointSeconds + " s; events captured without interrupting the solve).");
                BenchmarkRunner.BenchmarkResult benchmarkResult = BenchmarkRunner.run(
                        problem,
                        Duration.ofSeconds(effectiveSeconds),
                        seed,
                        checkpoints
                );
                printBenchmarkSummary(benchmarkResult, seed, effectiveSeconds, System.out);

                TimetableSolution solution = benchmarkResult.finalSolution();
                ScoreEvaluator.ScoreReport report = ScoreEvaluator.evaluate(solution);
                List<UnplacedReasonAnalyzer.UnplacedLessonReason> reasons = UnplacedReasonAnalyzer.analyze(solution);
                GridPrinter.printResultSummary(solution, benchmarkResult.wallElapsed(), report, reasons, System.out);
                writeHtmlIfRequested(htmlPath, solution, report, datasetLabel, seed, effectiveSeconds,
                        benchmarkResult.wallElapsed());
                if (!noGrid) {
                    GridPrinter.printTimetableGrids(solution, System.out);
                }
            } else {
                System.out.println("Running P0-2 Section 7.3 rules solve for " + effectiveSeconds
                        + " s (seed " + seed + "; hard H-01..H-09, soft S-01..S-04).");
                SolverRunner.SolveResult result = SolverRunner.solve(
                        problem,
                        Duration.ofSeconds(effectiveSeconds),
                        seed
                );
                ScoreEvaluator.ScoreReport report = ScoreEvaluator.evaluate(result.solution());
                List<UnplacedReasonAnalyzer.UnplacedLessonReason> reasons =
                        UnplacedReasonAnalyzer.analyze(result.solution());
                GridPrinter.printResultSummary(result.solution(), result.elapsed(), report, reasons, System.out);
                writeHtmlIfRequested(htmlPath, result.solution(), report, datasetLabel, seed, effectiveSeconds,
                        result.elapsed());
                if (!noGrid) {
                    GridPrinter.printTimetableGrids(result.solution(), System.out);
                }
            }
        } catch (IllegalArgumentException e) {
            System.err.println("ERROR: " + e.getMessage());
            printUsage();
            System.exit(2);
        } catch (DatasetException e) {
            System.err.println("DATASET ERROR: " + e.getMessage());
            System.exit(1);
        } catch (RuntimeException e) {
            System.err.println("PROTOTYPE ERROR: " + e.getClass().getSimpleName() + ": " + e.getMessage());
            e.printStackTrace(System.err);
            System.exit(1);
        }
    }

    private static void writeHtmlIfRequested(
            Path htmlPath,
            TimetableSolution solution,
            ScoreEvaluator.ScoreReport report,
            String datasetLabel,
            long seed,
            int solveBudgetSeconds,
            Duration wallElapsed
    ) {
        if (htmlPath == null) {
            return;
        }
        String generatedAt = LocalDateTime.now().withNano(0).format(DateTimeFormatter.ISO_LOCAL_DATE_TIME);
        HtmlReportExporter.RunInfo run = new HtmlReportExporter.RunInfo(
                datasetLabel,
                seed,
                solveBudgetSeconds,
                wallElapsed,
                generatedAt
        );
        HtmlReportExporter.write(htmlPath, solution, report, run);
        System.out.println("HTML timetable report written to: " + htmlPath.toAbsolutePath());
    }

    private static void printBenchmarkSummary(
            BenchmarkRunner.BenchmarkResult result,
            long seed,
            int seconds,
            java.io.PrintStream out
    ) {
        out.println();
        out.println("=== P0-2 benchmark summary ===");
        out.println("Seed: " + seed + "; solve budget: " + seconds + " s");
        out.println("First initialized solution: " + formatMillis(result.firstInitializedMillis()));
        out.println("First hard-valid solution (hard=0): "
                + (result.firstHardValidMillis() == null ? "not reached within budget"
                : formatMillis(result.firstHardValidMillis())));
        out.println("First complete solution (hard=0, medium=0): "
                + (result.firstCompleteMillis() == null ? "not reached within budget"
                : formatMillis(result.firstCompleteMillis())));
        out.println("Initialized best-solution events: " + result.bestSolutionEvents());
        for (BenchmarkRunner.CheckpointResult checkpoint : result.checkpoints()) {
            String suffix = checkpoint.target().toSeconds() + " s";
            if (checkpoint.score() == null) {
                out.println("Checkpoint " + suffix + ": no initialized best solution yet");
            } else {
                out.println("Checkpoint " + suffix + ": score=" + checkpoint.score()
                        + " observedAt=" + checkpoint.observedAtMillis() + " ms"
                        + ", placed=" + checkpoint.placedLessons()
                        + ", hardValid=" + (checkpoint.hardValid() ? "yes" : "no")
                        + ", complete=" + (checkpoint.complete() ? "yes" : "no"));
            }
        }
        out.println("Measured wall time: " + result.wallElapsed().toMillis() + " ms");
    }

    private static String formatMillis(long millis) {
        return millis + " ms";
    }

    private static boolean isKnownScenario(String name) {
        return name.equals(FictionalDatasets.TWO_CLASS)
                || name.equals(FictionalDatasets.FOUR_CLASS)
                || name.equals(FictionalDatasets.TWENTY_CLASS)
                || name.equals(FictionalDatasets.IMPOSSIBLE_DAILY_LIMIT);
    }

    private static List<Long> parseWeights(String value) {
        String[] parts = value.split(",");
        if (parts.length != 4) {
            throw new IllegalArgumentException("--weights requires exactly four values: class,teacher,heavy,spread");
        }
        List<Long> weights = new ArrayList<>();
        for (String part : parts) {
            long weight;
            try {
                weight = Long.parseLong(part.trim());
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("Invalid weight '" + part + "'");
            }
            if (weight <= 0) {
                throw new IllegalArgumentException("Weights must be positive");
            }
            weights.add(weight);
        }
        return weights;
    }

    private static List<Integer> parseCheckpoints(String value) {
        TreeSet<Integer> sorted = new TreeSet<>();
        for (String part : value.split(",")) {
            int checkpoint;
            try {
                checkpoint = Integer.parseInt(part.trim());
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("Invalid checkpoint '" + part + "'");
            }
            if (checkpoint <= 0) {
                throw new IllegalArgumentException("Checkpoints must be positive seconds");
            }
            sorted.add(checkpoint);
        }
        if (sorted.isEmpty()) {
            throw new IllegalArgumentException("--checkpoints requires at least one value");
        }
        return new ArrayList<>(sorted);
    }

    private static void printUsage() {
        System.out.println("Usage: PrototypeMain [options]");
        System.out.println("  --scenario <name>   two-class (default) | four-class | twenty-class | impossible-daily-limit");
        System.out.println("  --dataset <path>    JSON dataset file instead of a built-in scenario");
        System.out.println("  --seconds <n>       normal solve: 1-120 s (default " + DEFAULT_SMOKE_SECONDS
                + "); benchmark: 1-" + MAX_BENCHMARK_SECONDS + " s (default " + DEFAULT_BENCHMARK_SECONDS + ")");
        System.out.println("  --seed <n>          Timefold random seed (default 0)");
        System.out.println("  --weights <c,t,h,s> override classGap,teacherGap,heavySubject,subjectSpread weights");
        System.out.println("  --weekly-limit <n>  override the global hard weekly limit (default 16, 1-35; per-teacher overrides in dataset JSON still apply)");
        System.out.println("  --benchmark         record first feasible/complete times and checkpoint scores in one solve");
        System.out.println("  --checkpoints <s,...> benchmark checkpoint seconds (default 30,120,600 filtered to --seconds)");
        System.out.println("  --no-grid           do not print class timetable grids");
        System.out.println("  --html <path>       export final result to a readable HTML report (class and teacher weekly grids)");
        System.out.println("  --help              show this message");
    }
}
