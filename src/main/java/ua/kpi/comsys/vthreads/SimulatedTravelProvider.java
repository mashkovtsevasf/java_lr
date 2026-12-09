package ua.kpi.comsys.vthreads;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Supplier;
import java.util.random.RandomGenerator;

// Imitates a remote provider: blocking I/O via Thread.sleep and random failures.
public class SimulatedTravelProvider implements TravelProvider {

    private static final long MIN_DELAY_MS = 200;
    private static final long MAX_DELAY_MS = 800;
    private static final double FAILURE_PROBABILITY = 0.15;

    private final String name;
    private final long minDelayMs;
    private final long maxDelayMs;
    private final double failureProbability;
    private final Supplier<RandomGenerator> random;

    public SimulatedTravelProvider(String name, long minDelayMs, long maxDelayMs,
                                   double failureProbability, Supplier<RandomGenerator> random) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("name cannot be null or blank");
        }
        if (minDelayMs < 0 || maxDelayMs < minDelayMs) {
            throw new IllegalArgumentException("invalid delay range");
        }
        if (failureProbability < 0 || failureProbability > 1) {
            throw new IllegalArgumentException("failureProbability must be in [0, 1]");
        }
        if (random == null) {
            throw new IllegalArgumentException("random cannot be null");
        }
        this.name = name;
        this.minDelayMs = minDelayMs;
        this.maxDelayMs = maxDelayMs;
        this.failureProbability = failureProbability;
        this.random = random;
    }

    // SkyScanner, Booking and Expedia with the 200-800 ms range scaled by delayScale.
    public static List<TravelProvider> defaults(double delayScale) {
        if (delayScale < 0) {
            throw new IllegalArgumentException("delayScale cannot be negative");
        }
        long min = Math.round(MIN_DELAY_MS * delayScale);
        long max = Math.round(MAX_DELAY_MS * delayScale);
        return List.of("SkyScanner", "Booking", "Expedia").stream()
                .<TravelProvider>map(providerName -> new SimulatedTravelProvider(
                        providerName, min, max, FAILURE_PROBABILITY, ThreadLocalRandom::current))
                .toList();
    }

    @Override
    public String name() {
        return name;
    }

    @Override
    public List<TravelOffer> search(SearchQuery query) {
        RandomGenerator rnd = random.get();
        pause(rnd.nextLong(minDelayMs, maxDelayMs + 1));
        if (rnd.nextDouble() < failureProbability) {
            throw new RuntimeException("Provider timeout");
        }
        int count = rnd.nextInt(1, 4);
        List<TravelOffer> offers = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            BigDecimal price = BigDecimal.valueOf(rnd.nextLong(5_000, 250_001), 2);
            double rating = rnd.nextInt(10, 51) / 10.0;
            String details = "%s: %s -> %s on %s"
                    .formatted(name, query.origin(), query.destination(), query.date());
            offers.add(new TravelOffer(name, price, rating, details));
        }
        return offers;
    }

    private void pause(long millis) {
        if (millis <= 0) {
            return;
        }
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while waiting for " + name, e);
        }
    }
}
