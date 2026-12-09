package ua.kpi.comsys.vthreads;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

// Shared validation and result assembly. Subclasses decide how providers are queried.
public abstract class AbstractFlightHotelAggregator
        implements FlightHotelAggregator, AutoCloseable {

    private final List<TravelProvider> providers;

    protected AbstractFlightHotelAggregator(List<TravelProvider> providers) {
        if (providers == null || providers.isEmpty()) {
            throw new IllegalArgumentException("providers cannot be null or empty");
        }
        this.providers = List.copyOf(providers);
    }

    @Override
    public final AggregatedResult aggregateOffers(SearchQuery query) {
        SearchQueryValidator.validate(query);
        long start = System.nanoTime();
        List<TravelOffer> offers = List.copyOf(collectOffers(query));
        long elapsedMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);
        return new AggregatedResult("TRACE-FLIGHT-" + UUID.randomUUID(), query, offers, elapsedMs);
    }

    @Override
    public abstract void close();

    protected abstract List<TravelOffer> collectOffers(SearchQuery query);

    protected final List<TravelProvider> providers() {
        return providers;
    }

    // Submits one task per provider and waits for all of them. A failed provider is skipped.
    protected final List<TravelOffer> collectBlocking(ExecutorService executor, SearchQuery query) {
        List<Future<List<TravelOffer>>> futures = new ArrayList<>();
        for (TravelProvider provider : providers) {
            futures.add(executor.submit(() -> provider.search(query)));
        }
        List<TravelOffer> offers = new ArrayList<>();
        for (Future<List<TravelOffer>> future : futures) {
            try {
                offers.addAll(future.get());
            } catch (ExecutionException e) {
                // provider failed, its result is ignored
            } catch (InterruptedException e) {
                futures.forEach(f -> f.cancel(true));
                Thread.currentThread().interrupt();
                throw new IllegalStateException("Interrupted while collecting offers", e);
            }
        }
        return offers;
    }
}
