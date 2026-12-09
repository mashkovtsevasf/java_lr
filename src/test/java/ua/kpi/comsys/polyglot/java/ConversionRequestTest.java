package ua.kpi.comsys.polyglot.java;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class ConversionRequestTest {

    @Test
    void storesComponents() {
        var request = new ConversionRequest("USD", "EUR", new BigDecimal("10.50"));
        assertEquals("USD", request.sourceCurrency());
        assertEquals("EUR", request.targetCurrency());
        assertEquals(new BigDecimal("10.50"), request.amount());
    }

    @Test
    void recordsWithSameValuesAreEqual() {
        assertEquals(new ConversionRequest("USD", "EUR", BigDecimal.TEN),
                new ConversionRequest("USD", "EUR", BigDecimal.TEN));
    }

    @Test
    void nullSourceCurrencyIsRejected() {
        var ex = assertThrows(NullPointerException.class,
                () -> new ConversionRequest(null, "EUR", BigDecimal.ONE));
        assertEquals("Source currency required", ex.getMessage());
    }

    @Test
    void nullTargetCurrencyIsRejected() {
        var ex = assertThrows(NullPointerException.class,
                () -> new ConversionRequest("USD", null, BigDecimal.ONE));
        assertEquals("Target currency required", ex.getMessage());
    }

    @Test
    void nullAmountIsRejected() {
        var ex = assertThrows(IllegalArgumentException.class,
                () -> new ConversionRequest("USD", "EUR", null));
        assertEquals("Amount must be positive", ex.getMessage());
    }

    @Test
    void zeroAmountIsRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> new ConversionRequest("USD", "EUR", BigDecimal.ZERO));
    }

    @Test
    void negativeAmountIsRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> new ConversionRequest("USD", "EUR", new BigDecimal("-0.01")));
    }
}
