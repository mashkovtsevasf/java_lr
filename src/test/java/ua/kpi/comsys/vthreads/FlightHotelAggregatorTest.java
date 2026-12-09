package ua.kpi.comsys.vthreads;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

@Timeout(10)
class FlightHotelAggregatorTest {

    private static final Pattern TRACE_ID = Pattern.compile(
            "TRACE-FLIGHT-[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}");

    private interface Factory {
        AbstractFlightHotelAggregator create(List<TravelProvider> providers);
    }

    private static Stream<Arguments> factories() {
        return Stream.of(
                Arguments.of("ThreadPool",
                        (Factory) providers -> new ThreadPoolFlightHotelAggregator(providers, 4)),
                Arguments.of("CompletableFuture",
                        (Factory) providers -> new CompletableFutureFlightHotelAggregator(
                                providers, 4)),
                Arguments.of("VirtualThreads",
                        (Factory) VirtualThreadFlightHotelAggregator::new));
    }

    private static SearchQuery query() {
        return new SearchQuery("KBP", "LHR", LocalDate.now().plusDays(20));
    }

    private static TravelOffer offer(String provider, String price) {
        return new TravelOffer(provider, new BigDecimal(price), 4.5, "details");
    }

    private record Stub(String name, List<TravelOffer> offers, long delayMs, boolean fails,
                        List<Boolean> virtualFlags) implements TravelProvider {

        static Stub ok(String name, TravelOffer... offers) {
            return new Stub(name, List.of(offers), 0, false, new CopyOnWriteArrayList<>());
        }

        static Stub failing(String name) {
            return new Stub(name, List.of(), 0, true, new CopyOnWriteArrayList<>());
        }

        static Stub slow(String name, long delayMs) {
            return new Stub(name, List.of(offer(name, "100.00")), delayMs, false,
                    new CopyOnWriteArrayList<>());
        }

        @Override
        public List<TravelOffer> search(SearchQuery query) {
            virtualFlags.add(Thread.currentThread().isVirtual());
            if (delayMs > 0) {
                try {
                    Thread.sleep(delayMs);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new IllegalStateException(e);
                }
            }
            if (fails) {
                throw new RuntimeException("Provider timeout");
            }
            return offers;
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("factories")
    void collectsOffersFromAllProviders(String name, Factory factory) {
        var providers = List.<TravelProvider>of(
                Stub.ok("A", offer("A", "100.00")),
                Stub.ok("B", offer("B", "200.00"), offer("B", "250.00")),
                Stub.ok("C", offer("C", "300.00")));
        try (var aggregator = factory.create(providers)) {
            var result = aggregator.aggregateOffers(query());
            assertEquals(4, result.offers().size());
            assertEquals(List.of("A", "B", "B", "C"),
                    result.offers().stream().map(TravelOffer::providerName).toList());
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("factories")
    void resultKeepsQueryAndHasTraceId(String name, Factory factory) {
        var providers = List.<TravelProvider>of(Stub.ok("A", offer("A", "100.00")));
        try (var aggregator = factory.create(providers)) {
            var query = query();
            var result = aggregator.aggregateOffers(query);
            assertEquals(query, result.query());
            assertTrue(TRACE_ID.matcher(result.traceId()).matches(), result.traceId());
            assertTrue(result.executionTimeMs() >= 0);
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("factories")
    void traceIdsAreUnique(String name, Factory factory) {
        var providers = List.<TravelProvider>of(Stub.ok("A", offer("A", "100.00")));
        try (var aggregator = factory.create(providers)) {
            var first = aggregator.aggregateOffers(query());
            var second = aggregator.aggregateOffers(query());
            assertFalse(first.traceId().equals(second.traceId()));
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("factories")
    void failedProviderIsIgnored(String name, Factory factory) {
        var providers = List.<TravelProvider>of(
                Stub.ok("A", offer("A", "100.00")),
                Stub.failing("B"),
                Stub.ok("C", offer("C", "300.00")));
        try (var aggregator = factory.create(providers)) {
            var result = aggregator.aggregateOffers(query());
            assertEquals(List.of("A", "C"),
                    result.offers().stream().map(TravelOffer::providerName).toList());
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("factories")
    void allProvidersFailingGivesEmptyOffers(String name, Factory factory) {
        var providers = List.<TravelProvider>of(Stub.failing("A"), Stub.failing("B"));
        try (var aggregator = factory.create(providers)) {
            assertTrue(aggregator.aggregateOffers(query()).offers().isEmpty());
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("factories")
    void providersAreQueriedInParallel(String name, Factory factory) {
        var providers = List.<TravelProvider>of(
                Stub.slow("A", 200), Stub.slow("B", 200), Stub.slow("C", 200));
        try (var aggregator = factory.create(providers)) {
            long start = System.nanoTime();
            var result = aggregator.aggregateOffers(query());
            long elapsedMs = (System.nanoTime() - start) / 1_000_000;
            assertEquals(3, result.offers().size());
            assertTrue(elapsedMs < 500, "sequential execution would take 600 ms, got " + elapsedMs);
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("factories")
    void invalidQueryIsRejectedBeforeCallingProviders(String name, Factory factory) {
        var stub = Stub.ok("A", offer("A", "100.00"));
        try (var aggregator = factory.create(List.of(stub))) {
            var past = new SearchQuery("KBP", "LHR", LocalDate.now().minusDays(1));
            var same = new SearchQuery("KBP", "KBP", LocalDate.now().plusDays(1));
            assertThrows(IllegalArgumentException.class, () -> aggregator.aggregateOffers(past));
            assertThrows(IllegalArgumentException.class, () -> aggregator.aggregateOffers(same));
            assertThrows(IllegalArgumentException.class, () -> aggregator.aggregateOffers(null));
            assertTrue(stub.virtualFlags().isEmpty());
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("factories")
    void closeCanBeCalledTwice(String name, Factory factory) {
        var aggregator = factory.create(List.of(Stub.ok("A", offer("A", "100.00"))));
        aggregator.close();
        assertDoesNotThrow(aggregator::close);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("factories")
    void rejectsEmptyProviderList(String name, Factory factory) {
        assertThrows(IllegalArgumentException.class, () -> factory.create(List.of()));
        assertThrows(IllegalArgumentException.class, () -> factory.create(null));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("factories")
    void manyConcurrentRequestsFinish(String name, Factory factory) throws Exception {
        var providers = List.<TravelProvider>of(
                Stub.slow("A", 5), Stub.slow("B", 5), Stub.slow("C", 5));
        try (var aggregator = factory.create(providers);
             var clients = Executors.newVirtualThreadPerTaskExecutor()) {
            var futures = new ArrayList<Future<AggregatedResult>>();
            for (int i = 0; i < 200; i++) {
                futures.add(clients.submit(() -> aggregator.aggregateOffers(query())));
            }
            for (var future : futures) {
                assertEquals(3, future.get().offers().size());
            }
        }
    }

    @Test
    void virtualAggregatorRunsProvidersOnVirtualThreads() {
        var stub = Stub.ok("A", offer("A", "100.00"));
        try (var aggregator = new VirtualThreadFlightHotelAggregator(List.of(stub))) {
            aggregator.aggregateOffers(query());
        }
        assertEquals(List.of(true), stub.virtualFlags());
    }

    @Test
    void poolAggregatorsRunProvidersOnPlatformThreads() {
        var first = Stub.ok("A", offer("A", "100.00"));
        try (var aggregator = new ThreadPoolFlightHotelAggregator(List.of(first), 2)) {
            aggregator.aggregateOffers(query());
        }
        var second = Stub.ok("B", offer("B", "100.00"));
        try (var aggregator = new CompletableFutureFlightHotelAggregator(List.of(second), 2)) {
            aggregator.aggregateOffers(query());
        }
        assertEquals(List.of(false), first.virtualFlags());
        assertEquals(List.of(false), second.virtualFlags());
    }

    @Test
    void poolSizeMustBePositive() {
        var providers = List.<TravelProvider>of(Stub.ok("A", offer("A", "100.00")));
        assertThrows(IllegalArgumentException.class,
                () -> new ThreadPoolFlightHotelAggregator(providers, 0));
        assertThrows(IllegalArgumentException.class,
                () -> new CompletableFutureFlightHotelAggregator(providers, -1));
    }
}
