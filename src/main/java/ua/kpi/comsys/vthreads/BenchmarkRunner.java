package ua.kpi.comsys.vthreads;

import java.io.PrintStream;
import java.lang.management.ManagementFactory;
import java.lang.management.ThreadMXBean;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadLocalRandom;

public final class BenchmarkRunner {

    private static final List<String> AIRPORTS = List.of("KBP", "LHR", "JFK", "CDG", "FRA");

    public record Config(int requests, int warmup, int poolSize, double delayScale) {

        public Config {
            if (requests <= 0) {
                throw new IllegalArgumentException("requests must be greater than 0");
            }
            if (warmup < 0) {
                throw new IllegalArgumentException("warmup cannot be negative");
            }
            if (poolSize <= 0) {
                throw new IllegalArgumentException("pool must be greater than 0");
            }
            if (delayScale < 0) {
                throw new IllegalArgumentException("scale cannot be negative");
            }
        }

        public static Config defaults() {
            return new Config(10_000, 1_000, 10, 1.0);
        }

        // Accepts key=value pairs: requests, warmup, pool, scale.
        public static Config fromArgs(String[] args) {
            Config defaults = defaults();
            int requests = defaults.requests();
            int warmup = defaults.warmup();
            int pool = defaults.poolSize();
            double scale = defaults.delayScale();
            for (String arg : args) {
                String[] parts = arg.split("=", 2);
                if (parts.length != 2) {
                    throw new IllegalArgumentException("Expected key=value, got: " + arg);
                }
                try {
                    switch (parts[0]) {
                        case "requests" -> requests = Integer.parseInt(parts[1]);
                        case "warmup" -> warmup = Integer.parseInt(parts[1]);
                        case "pool" -> pool = Integer.parseInt(parts[1]);
                        case "scale" -> scale = Double.parseDouble(parts[1]);
                        default -> throw new IllegalArgumentException(
                                "Unknown option: " + parts[0]);
                    }
                } catch (NumberFormatException e) {
                    throw new IllegalArgumentException("Invalid number in: " + arg, e);
                }
            }
            return new Config(requests, warmup, pool, scale);
        }
    }

    public record Result(String approach, long totalTimeMs, double throughput,
                         double p50Ms, double p95Ms, double p99Ms,
                         int peakThreads, long heapMb) {
    }

    private final PrintStream out;

    public BenchmarkRunner(PrintStream out) {
        this.out = out;
    }

    public List<Result> runAll(Config config) {
        List<TravelProvider> providers = SimulatedTravelProvider.defaults(config.delayScale());
        List<Result> results = new ArrayList<>();
        try (var aggregator = new ThreadPoolFlightHotelAggregator(providers, config.poolSize())) {
            results.add(run("ThreadPool", aggregator, config));
        }
        try (var aggregator =
                     new CompletableFutureFlightHotelAggregator(providers, config.poolSize())) {
            results.add(run("CompletableFuture", aggregator, config));
        }
        try (var aggregator = new VirtualThreadFlightHotelAggregator(providers)) {
            results.add(run("VirtualThreads", aggregator, config));
        }
        return results;
    }

    public Result run(String approach, FlightHotelAggregator aggregator, Config config) {
        out.printf("Running %s: warm-up %d, measured %d requests...%n",
                approach, config.warmup(), config.requests());
        System.gc();
        execute(aggregator, config.warmup(), null);

        ThreadMXBean threads = ManagementFactory.getThreadMXBean();
        threads.resetPeakThreadCount();
        long[] latencies = new long[config.requests()];
        long start = System.nanoTime();
        execute(aggregator, config.requests(), latencies);
        long totalNanos = System.nanoTime() - start;
        int peakThreads = threads.getPeakThreadCount();
        long heapMb = usedHeapMb();

        Arrays.sort(latencies);
        double seconds = totalNanos / 1_000_000_000.0;
        return new Result(approach, totalNanos / 1_000_000, config.requests() / seconds,
                percentileMs(latencies, 50), percentileMs(latencies, 95),
                percentileMs(latencies, 99), peakThreads, heapMb);
    }

    // Nearest-rank percentile of an ascending array of nanosecond values, in milliseconds.
    public static double percentileMs(long[] sortedNanos, double percentile) {
        if (sortedNanos.length == 0) {
            throw new IllegalArgumentException("no samples");
        }
        int rank = (int) Math.ceil(percentile / 100.0 * sortedNanos.length);
        int index = Math.min(Math.max(rank - 1, 0), sortedNanos.length - 1);
        return sortedNanos[index] / 1_000_000.0;
    }

    public static long usedHeapMb() {
        Runtime runtime = Runtime.getRuntime();
        return (runtime.totalMemory() - runtime.freeMemory()) / (1024 * 1024);
    }

    // All requests are issued concurrently from virtual threads, as a neutral load generator.
    private static void execute(FlightHotelAggregator aggregator, int count, long[] latencies) {
        try (ExecutorService clients = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int i = 0; i < count; i++) {
                int index = i;
                clients.submit(() -> {
                    long begin = System.nanoTime();
                    aggregator.aggregateOffers(randomQuery());
                    if (latencies != null) {
                        latencies[index] = System.nanoTime() - begin;
                    }
                });
            }
        }
    }

    private static SearchQuery randomQuery() {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        int from = random.nextInt(AIRPORTS.size());
        int to = (from + 1 + random.nextInt(AIRPORTS.size() - 1)) % AIRPORTS.size();
        return new SearchQuery(AIRPORTS.get(from), AIRPORTS.get(to),
                LocalDate.now().plusDays(random.nextInt(1, 361)));
    }
}
