package ua.kpi.comsys.java;

import java.math.BigDecimal;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import ua.kpi.comsys.polyglot.java.ConversionRequest;
import ua.kpi.comsys.polyglot.java.JavaRateRepository;
import ua.kpi.comsys.polyglot.kotlin.CurrencyRiskProcessor;
import ua.kpi.comsys.polyglot.kotlin.RateRepositoryExtensionsKt;

public class HybridApp {

    public static void main(String[] args) {
        System.out.println("=== Java 25 - Kotlin Polyglot Interop Application ===");

        var repo = new JavaRateRepository();

        String badge = RateRepositoryExtensionsKt.formattedHeader(repo);
        System.out.println("Extension Result: " + badge);

        var requests = List.of(
                new ConversionRequest("USD", "EUR", new BigDecimal("100")),
                new ConversionRequest("EUR", "UAH", new BigDecimal("250.50")),
                new ConversionRequest("USD", "JPY", new BigDecimal("1000")));

        try (var service = new CurrencyRiskProcessor(repo)) {
            CompletableFuture<List<BigDecimal>> future = service.convertBatchAsync(requests);
            var result = future.join();
            System.out.println("Processed result: " + result);

            var custom = service.convertBatchAsync(requests, new BigDecimal("0.5"), "VIP").join();
            System.out.println("With fallback rate 0.5, VIP: " + custom);
        }
    }
}
