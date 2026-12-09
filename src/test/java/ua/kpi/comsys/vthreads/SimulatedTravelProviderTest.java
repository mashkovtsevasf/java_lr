package ua.kpi.comsys.vthreads;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Random;
import org.junit.jupiter.api.Test;

class SimulatedTravelProviderTest {

    private static final SearchQuery QUERY =
            new SearchQuery("KBP", "LHR", LocalDate.now().plusDays(10));

    private static SimulatedTravelProvider provider(long min, long max, double failure) {
        return new SimulatedTravelProvider("Test", min, max, failure, () -> new Random(7));
    }

    @Test
    void failsWithProviderTimeout() {
        var ex = assertThrows(RuntimeException.class, () -> provider(0, 0, 1.0).search(QUERY));
        assertEquals("Provider timeout", ex.getMessage());
    }

    @Test
    void returnsOffersWithinAllowedRanges() {
        var offers = provider(0, 0, 0.0).search(QUERY);
        assertFalse(offers.isEmpty());
        for (var offer : offers) {
            assertEquals("Test", offer.providerName());
            assertTrue(offer.price().compareTo(new BigDecimal("50.00")) >= 0);
            assertTrue(offer.price().compareTo(new BigDecimal("2500.00")) <= 0);
            assertTrue(offer.rating() >= 1.0 && offer.rating() <= 5.0);
            assertTrue(offer.details().contains("KBP"));
        }
    }

    @Test
    void generatesOneToThreeOffers() {
        for (int seed = 0; seed < 50; seed++) {
            int s = seed;
            var provider = new SimulatedTravelProvider("Test", 0, 0, 0.0, () -> new Random(s));
            int size = provider.search(QUERY).size();
            assertTrue(size >= 1 && size <= 3);
        }
    }

    @Test
    void blocksForAtLeastTheMinimumDelay() {
        long start = System.nanoTime();
        provider(60, 60, 0.0).search(QUERY);
        long elapsedMs = (System.nanoTime() - start) / 1_000_000;
        assertTrue(elapsedMs >= 50, "elapsed " + elapsedMs);
    }

    @Test
    void interruptedThreadAbortsTheCall() {
        Thread.currentThread().interrupt();
        try {
            assertThrows(IllegalStateException.class, () -> provider(100, 100, 0.0).search(QUERY));
            assertTrue(Thread.currentThread().isInterrupted());
        } finally {
            Thread.interrupted();
        }
    }

    @Test
    void defaultsContainThreeNamedProviders() {
        var providers = SimulatedTravelProvider.defaults(0);
        assertEquals(3, providers.size());
        assertEquals("SkyScanner", providers.get(0).name());
        assertEquals("Booking", providers.get(1).name());
        assertEquals("Expedia", providers.get(2).name());
    }

    @Test
    void rejectsInvalidArguments() {
        assertThrows(IllegalArgumentException.class, () -> provider(-1, 5, 0.1));
        assertThrows(IllegalArgumentException.class, () -> provider(10, 5, 0.1));
        assertThrows(IllegalArgumentException.class, () -> provider(0, 5, 1.5));
        assertThrows(IllegalArgumentException.class, () -> provider(0, 5, -0.1));
        assertThrows(IllegalArgumentException.class,
                () -> new SimulatedTravelProvider(" ", 0, 5, 0.1, () -> new Random()));
        assertThrows(IllegalArgumentException.class,
                () -> new SimulatedTravelProvider("Test", 0, 5, 0.1, null));
        assertThrows(IllegalArgumentException.class, () -> SimulatedTravelProvider.defaults(-1));
    }
}
