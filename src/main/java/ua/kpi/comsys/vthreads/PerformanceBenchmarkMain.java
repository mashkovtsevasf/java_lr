package ua.kpi.comsys.vthreads;

import java.util.List;

public final class PerformanceBenchmarkMain {

    private PerformanceBenchmarkMain() {
    }

    public static void main(String[] args) {
        BenchmarkRunner.Config config = BenchmarkRunner.Config.fromArgs(args);
        System.out.printf("Benchmark: requests=%d, warm-up=%d, pool=%d, delay scale=%.3f%n%n",
                config.requests(), config.warmup(), config.poolSize(), config.delayScale());
        List<BenchmarkRunner.Result> results = new BenchmarkRunner(System.out).runAll(config);
        System.out.println();
        printReport(results);
    }

    static void printReport(List<BenchmarkRunner.Result> results) {
        System.out.printf("%-18s %10s %10s %9s %9s %9s %13s %9s%n",
                "Approach", "Total ms", "ops/sec", "p50 ms", "p95 ms", "p99 ms",
                "Peak threads", "Heap MB");
        for (BenchmarkRunner.Result r : results) {
            System.out.printf("%-18s %10d %10.1f %9.1f %9.1f %9.1f %13d %9d%n",
                    r.approach(), r.totalTimeMs(), r.throughput(),
                    r.p50Ms(), r.p95Ms(), r.p99Ms(), r.peakThreads(), r.heapMb());
        }
    }
}
