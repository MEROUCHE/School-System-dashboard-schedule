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
        if (timeLimit.isZero() || timeLimit.isNegative()) {
            throw new IllegalArgumentException("timeLimit must be positive");
        }
        SolverConfig solverConfig = new SolverConfig()
                .withSolutionClass(TimetableSolution.class)
                .withEntityClasses(Lesson.class)
                .withConstraintProviderClass(PrototypeConstraintProvider.class)
                .withRandomSeed(0L)
                .withTerminationSpentLimit(timeLimit);
        SolverFactory<TimetableSolution> solverFactory = SolverFactory.create(solverConfig);
        Solver<TimetableSolution> solver = solverFactory.buildSolver();
        long startNanos = System.nanoTime();
        TimetableSolution solution = solver.solve(problem);
        long elapsedNanos = System.nanoTime() - startNanos;
        return new SolveResult(solution, Duration.ofNanos(elapsedNanos));
    }
}
