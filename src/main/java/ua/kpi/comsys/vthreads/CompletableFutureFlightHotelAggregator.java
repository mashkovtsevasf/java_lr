package ua.kpi.comsys.vthreads;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

// Asynchronous model: supplyAsync per provider, results combined with allOf.
public class CompletableFutureFlightHotelAggregator extends AbstractFlightHotelAggregator {

    private final ExecutorService executor;

    public CompletableFutureFlightHotelAggregator(List<TravelProvider> providers, int poolSize) {
        super(providers);
        if (poolSize <= 0) {
            throw new IllegalArgumentException("poolSize must be greater than 0");
        }
        executor = Executors.newFixedThreadPool(poolSize, new DaemonThreadFactory("provider-cf-"));
    }

    @Override
    protected List<TravelOffer> collectOffers(SearchQuery query) {
        List<CompletableFuture<List<TravelOffer>>> futures = providers().stream()
                .map(provider -> CompletableFuture
                        .supplyAsync(() -> provider.search(query), executor)
                        .exceptionally(error -> List.<TravelOffer>of()))
                .toList();
        CompletableFuture<List<TravelOffer>> combined = CompletableFuture
                .allOf(futures.toArray(CompletableFuture[]::new))
                .thenApply(done -> futures.stream().flatMap(f -> f.join().stream()).toList());
        try {
            return combined.get();
        } catch (ExecutionException e) {
            throw new IllegalStateException("Unexpected failure while combining offers", e);
        } catch (InterruptedException e) {
            combined.cancel(true);
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while collecting offers", e);
        }
    }

    @Override
    public void close() {
        executor.shutdown();
        try {
            if (!executor.awaitTermination(5, TimeUnit.SECONDS)) {
                executor.shutdownNow();
            }
        } catch (InterruptedException e) {
            executor.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }
}
