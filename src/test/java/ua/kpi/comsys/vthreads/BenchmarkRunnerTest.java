package ua.kpi.comsys.vthreads;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.OutputStream;
import java.io.PrintStream;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

class BenchmarkRunnerTest {

    @Test
    void defaultsMatchTheAssignment() {
        var config = BenchmarkRunner.Config.defaults();
        assertEquals(10_000, config.requests());
        assertEquals(1_000, config.warmup());
        assertEquals(10, config.poolSize());
        assertEquals(1.0, config.delayScale());
    }

    @Test
    void parsesArguments() {
        var config = BenchmarkRunner.Config.fromArgs(
                new String[] {"requests=500", "warmup=50", "pool=4", "scale=0.1"});
        assertEquals(new BenchmarkRunner.Config(500, 50, 4, 0.1), config);
    }

    @Test
    void noArgumentsGiveDefaults() {
        var config = BenchmarkRunner.Config.fromArgs(new String[0]);
        assertEquals(BenchmarkRunner.Config.defaults(), config);
    }

    @Test
    void rejectsBadArguments() {
        assertThrows(IllegalArgumentException.class,
                () -> BenchmarkRunner.Config.fromArgs(new String[] {"requests"}));
        assertThrows(IllegalArgumentException.class,
                () -> BenchmarkRunner.Config.fromArgs(new String[] {"requests=abc"}));
        assertThrows(IllegalArgumentException.class,
                () -> BenchmarkRunner.Config.fromArgs(new String[] {"threads=4"}));
    }

    @Test
    void rejectsInvalidConfig() {
        assertThrows(IllegalArgumentException.class, () -> new BenchmarkRunner.Config(0, 0, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> new BenchmarkRunner.Config(1, -1, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> new BenchmarkRunner.Config(1, 0, 0, 1));
        assertThrows(IllegalArgumentException.class, () -> new BenchmarkRunner.Config(1, 0, 1, -1));
    }

    @Test
    void percentilesUseNearestRank() {
        long[] sorted = {1_000_000, 2_000_000, 3_000_000, 4_000_000};
        assertEquals(2.0, BenchmarkRunner.percentileMs(sorted, 50));
        assertEquals(4.0, BenchmarkRunner.percentileMs(sorted, 95));
        assertEquals(4.0, BenchmarkRunner.percentileMs(sorted, 99));
        assertEquals(1.0, BenchmarkRunner.percentileMs(sorted, 0));
        assertEquals(4.0, BenchmarkRunner.percentileMs(sorted, 100));
    }

    @Test
    void percentileOfEmptyArrayIsRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> BenchmarkRunner.percentileMs(new long[0], 50));
    }

    @Test
    void heapUsageIsPositive() {
        assertTrue(BenchmarkRunner.usedHeapMb() > 0);
    }

    @Test
    @Timeout(60)
    void runsAllThreeApproaches() {
        var runner = new BenchmarkRunner(new PrintStream(OutputStream.nullOutputStream()));
        var results = runner.runAll(new BenchmarkRunner.Config(60, 6, 4, 0.01));
        assertEquals(List.of("ThreadPool", "CompletableFuture", "VirtualThreads"),
                results.stream().map(BenchmarkRunner.Result::approach).toList());
        for (var result : results) {
            assertTrue(result.throughput() > 0);
            assertTrue(result.p50Ms() <= result.p95Ms());
            assertTrue(result.p95Ms() <= result.p99Ms());
            assertTrue(result.peakThreads() > 0);
        }
    }

    @Test
    @Timeout(30)
    void reportCanBePrinted() {
        var results = List.of(new BenchmarkRunner.Result("X", 10, 100.0, 1, 2, 3, 20, 5));
        PerformanceBenchmarkMain.printReport(results);
    }
}
