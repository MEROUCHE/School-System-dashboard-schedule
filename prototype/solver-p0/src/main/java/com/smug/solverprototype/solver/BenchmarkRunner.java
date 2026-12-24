package com.smug.solverprototype.solver;

import ai.timefold.solver.core.api.score.HardMediumSoftScore;
import ai.timefold.solver.core.api.solver.Solver;
import com.smug.solverprototype.domain.Lesson;
import com.smug.solverprototype.domain.TimetableSolution;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Runs one solve while recording Timefold's best-solution events. This lets the
 * P0-2 benchmark report when the first initialized/hard-valid/complete solution
 * appeared and the best score observed at checkpoint times (for example 30 s,
 * 120 s and 600 s) without interrupting the solver.
 */
public final class BenchmarkRunner {

    private BenchmarkRunner() {
    }

    public record BestPoint(long timeMillisSpent, HardMediumSoftScore score, int placedLessons) {
    }

    public record CheckpointResult(
            Duration target,
            Long observedAtMillis,
            HardMediumSoftScore score,
            Integer placedLessons,
            boolean hardValid,
            boolean complete
    ) {
    }

    public record BenchmarkResult(
            TimetableSolution finalSolution,
            Duration wallElapsed,
            HardMediumSoftScore finalScore,
            long firstInitializedMillis,
            Long firstHardValidMillis,
            Long firstCompleteMillis,
            List<CheckpointResult> checkpoints,
            int bestSolutionEvents
    ) {
    }

    public static BenchmarkResult run(
            TimetableSolution problem,
            Duration timeLimit,
            long seed,
            List<Duration> checkpoints
    ) {
        if (timeLimit.isZero() || timeLimit.isNegative()) {
            throw new IllegalArgumentException("timeLimit must be positive");
        }
        for (Duration checkpoint : checkpoints) {
            if (checkpoint.isNegative()) {
                throw new IllegalArgumentException("checkpoints must not be negative");
            }
        }

        List<BestPoint> timeline = Collections.synchronizedList(new ArrayList<>());
        AtomicLong firstInitialized = new AtomicLong(-1L);
        AtomicLong firstHardValid = new AtomicLong(-1L);
        AtomicLong firstComplete = new AtomicLong(-1L);
        AtomicInteger initializedEvents = new AtomicInteger();

        Solver<TimetableSolution> solver = SolverRunner.buildSolver(timeLimit, seed);
        solver.addEventListener(event -> {
            if (!event.isNewBestSolutionInitialized()) {
                return;
            }
            HardMediumSoftScore score = (HardMediumSoftScore) event.getNewBestScore();
            TimetableSolution solution = event.getNewBestSolution();
            int placed = 0;
            for (Lesson lesson : solution.getLessons()) {
                if (lesson.isPlaced()) {
                    placed++;
                }
            }
            BestPoint point = new BestPoint(event.getTimeMillisSpent(), score, placed);
            timeline.add(point);
            initializedEvents.incrementAndGet();
            long time = event.getTimeMillisSpent();
            firstInitialized.compareAndSet(-1L, time);
            if (score.hardScore() == 0) {
                firstHardValid.compareAndSet(-1L, time);
                if (score.mediumScore() == 0) {
                    firstComplete.compareAndSet(-1L, time);
                }
            }
        });

        long startNanos = System.nanoTime();
        TimetableSolution finalSolution = solver.solve(problem);
        Duration wallElapsed = Duration.ofNanos(System.nanoTime() - startNanos);

        List<BestPoint> snapshot;
        synchronized (timeline) {
            snapshot = new ArrayList<>(timeline);
        }

        // Defensive fallback: normally the final best solution has an event.
        HardMediumSoftScore finalScore = finalSolution.getScore();
        if (snapshot.isEmpty() && finalScore != null) {
            int placed = (int) finalSolution.getLessons().stream().filter(Lesson::isPlaced).count();
            snapshot.add(new BestPoint(timeLimit.toMillis(), finalScore, placed));
            if (firstInitialized.get() < 0) {
                firstInitialized.set(timeLimit.toMillis());
            }
            if (finalScore.hardScore() == 0) {
                if (firstHardValid.get() < 0) {
                    firstHardValid.set(timeLimit.toMillis());
                }
                if (finalScore.mediumScore() == 0 && firstComplete.get() < 0) {
                    firstComplete.set(timeLimit.toMillis());
                }
            }
        }

        List<CheckpointResult> checkpointResults = new ArrayList<>();
        for (Duration target : checkpoints) {
            BestPoint observed = latestAtOrBefore(snapshot, target.toMillis());
            if (observed == null) {
                checkpointResults.add(new CheckpointResult(target, null, null, null, false, false));
            } else {
                checkpointResults.add(new CheckpointResult(
                        target,
                        observed.timeMillisSpent(),
                        observed.score(),
                        observed.placedLessons(),
                        observed.score().hardScore() == 0,
                        observed.score().hardScore() == 0 && observed.score().mediumScore() == 0
                ));
            }
        }

        return new BenchmarkResult(
                finalSolution,
                wallElapsed,
                finalScore,
                firstInitialized.get(),
                firstHardValid.get() < 0 ? null : firstHardValid.get(),
                firstComplete.get() < 0 ? null : firstComplete.get(),
                List.copyOf(checkpointResults),
                initializedEvents.get()
        );
    }

    private static BestPoint latestAtOrBefore(List<BestPoint> timeline, long targetMillis) {
        BestPoint latest = null;
        for (BestPoint point : timeline) {
            if (point.timeMillisSpent() <= targetMillis) {
                if (latest == null || point.timeMillisSpent() >= latest.timeMillisSpent()) {
                    latest = point;
                }
            }
        }
        return latest;
    }
}
