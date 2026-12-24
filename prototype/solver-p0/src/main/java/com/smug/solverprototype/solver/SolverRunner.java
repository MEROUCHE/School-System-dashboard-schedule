package com.smug.solverprototype.solver;

import ai.timefold.solver.core.api.solver.Solver;
import ai.timefold.solver.core.api.solver.SolverFactory;
import ai.timefold.solver.core.config.solver.SolverConfig;
import com.smug.solverprototype.domain.Lesson;
import com.smug.solverprototype.domain.TimetableSolution;

import java.time.Duration;

public final class SolverRunner {

    private SolverRunner() {
    }

    public record SolveResult(TimetableSolution solution, Duration elapsed) {
    }

    public static SolveResult solve(TimetableSolution problem, Duration timeLimit) {
        return solve(problem, timeLimit, 0L);
    }

    public static SolveResult solve(TimetableSolution problem, Duration timeLimit, long seed) {
        if (timeLimit.isZero() || timeLimit.isNegative()) {
            throw new IllegalArgumentException("timeLimit must be positive");
        }
        Solver<TimetableSolution> solver = buildSolver(timeLimit, seed);
        long startNanos = System.nanoTime();
        TimetableSolution solution = solver.solve(problem);
        long elapsedNanos = System.nanoTime() - startNanos;
        return new SolveResult(solution, Duration.ofNanos(elapsedNanos));
    }

    public static Solver<TimetableSolution> buildSolver(Duration timeLimit, long seed) {
        return buildSolverFactory(timeLimit, seed).buildSolver();
    }

    public static SolverFactory<TimetableSolution> buildSolverFactory(Duration timeLimit, long seed) {
        SolverConfig solverConfig = new SolverConfig()
                .withSolutionClass(TimetableSolution.class)
                .withEntityClasses(Lesson.class)
                .withConstraintProviderClass(TimetableConstraintProvider.class)
                .withRandomSeed(seed)
                .withTerminationSpentLimit(timeLimit);
        return SolverFactory.create(solverConfig);
    }
}
