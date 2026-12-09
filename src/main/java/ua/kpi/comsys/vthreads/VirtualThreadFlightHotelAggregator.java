package ua.kpi.comsys.vthreads;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

// Modern model: one virtual thread per provider call, blocking I/O does not hold an OS thread.
public class VirtualThreadFlightHotelAggregator extends AbstractFlightHotelAggregator {

    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();

    public VirtualThreadFlightHotelAggregator(List<TravelProvider> providers) {
        super(providers);
    }

    @Override
    protected List<TravelOffer> collectOffers(SearchQuery query) {
        return collectBlocking(executor, query);
    }

    @Override
    public void close() {
        executor.close();
    }
}
