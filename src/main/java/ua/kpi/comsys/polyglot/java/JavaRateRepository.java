package ua.kpi.comsys.polyglot.java;

import java.math.BigDecimal;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import org.jspecify.annotations.Nullable;

public class JavaRateRepository {

    public static final String MODULE_CODE = "FX-RISK-25";

    private static final int MIN_DELAY_MS = 150;
    private static final int MAX_DELAY_MS = 250;

    private final Map<String, BigDecimal> rates = Map.of(
            key("USD", "EUR"), new BigDecimal("0.92"),
            key("EUR", "USD"), new BigDecimal("1.09"),
            key("USD", "UAH"), new BigDecimal("41.50"),
            key("UAH", "USD"), new BigDecimal("0.0241"),
            key("EUR", "UAH"), new BigDecimal("45.20"),
            key("UAH", "EUR"), new BigDecimal("0.0221"),
            key("USD", "GBP"), new BigDecimal("0.79"),
            key("GBP", "USD"), new BigDecimal("1.27"));

    // Returns null when the currency pair is unknown.
    public @Nullable BigDecimal findExchangeRate(String from, String to) {
        pause(ThreadLocalRandom.current().nextInt(MIN_DELAY_MS, MAX_DELAY_MS + 1));
        return rates.get(key(from, to));
    }

    public RateFeePolicy getFeePolicy(String clientTier) {
        return new RateFeePolicy(new BigDecimal("0.01"), "VIP".equalsIgnoreCase(clientTier));
    }

    private static String key(String from, String to) {
        return from + "/" + to;
    }

    private static void pause(int millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while querying exchange rate", e);
        }
    }
}
