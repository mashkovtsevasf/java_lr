package ua.kpi.comsys.polyglot.java;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

@Timeout(10)
class JavaRateRepositoryTest {

    private final JavaRateRepository repository = new JavaRateRepository();

    @Test
    void knownPairReturnsRate() {
        assertEquals(new BigDecimal("0.92"), repository.findExchangeRate("USD", "EUR"));
        assertEquals(new BigDecimal("45.20"), repository.findExchangeRate("EUR", "UAH"));
    }

    @Test
    void unknownPairReturnsNull() {
        assertNull(repository.findExchangeRate("USD", "JPY"));
        assertNull(repository.findExchangeRate("XXX", "YYY"));
    }

    @Test
    void lookupBlocksForSimulatedIoDelay() {
        long start = System.nanoTime();
        repository.findExchangeRate("USD", "EUR");
        long elapsedMs = (System.nanoTime() - start) / 1_000_000;
        assertTrue(elapsedMs >= 140, "elapsed " + elapsedMs);
        assertTrue(elapsedMs < 1_000, "elapsed " + elapsedMs);
    }

    @Test
    void interruptedLookupFails() {
        Thread.currentThread().interrupt();
        try {
            assertThrows(IllegalStateException.class,
                    () -> repository.findExchangeRate("USD", "EUR"));
            assertTrue(Thread.currentThread().isInterrupted());
        } finally {
            Thread.interrupted();
        }
    }

    @Test
    void feePolicyIsOnePercent() {
        var policy = repository.getFeePolicy("STANDARD");
        assertEquals(new BigDecimal("0.01"), policy.feePercent());
        assertFalse(policy.isVip());
    }

    @Test
    void vipTierIsRecognizedIgnoringCase() {
        assertTrue(repository.getFeePolicy("VIP").isVip());
        assertTrue(repository.getFeePolicy("vip").isVip());
    }

    @Test
    void moduleCodeIsExposed() {
        assertEquals("FX-RISK-25", JavaRateRepository.MODULE_CODE);
    }
}
