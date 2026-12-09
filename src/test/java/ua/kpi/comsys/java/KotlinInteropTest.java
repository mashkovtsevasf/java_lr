package ua.kpi.comsys.java;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletionException;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import ua.kpi.comsys.polyglot.java.ConversionRequest;
import ua.kpi.comsys.polyglot.java.JavaRateRepository;
import ua.kpi.comsys.polyglot.kotlin.CurrencyRiskProcessor;
import ua.kpi.comsys.polyglot.kotlin.RateRepositoryExtensionsKt;

@Timeout(10)
class KotlinInteropTest {

    private static final List<ConversionRequest> REQUESTS = List.of(
            new ConversionRequest("USD", "EUR", new BigDecimal("100")),
            new ConversionRequest("USD", "JPY", new BigDecimal("10")));

    private static class InstantRepository extends JavaRateRepository {
        @Override
        public BigDecimal findExchangeRate(String from, String to) {
            return "USD".equals(from) && "EUR".equals(to) ? new BigDecimal("0.90") : null;
        }
    }

    private static void assertValue(String expected, BigDecimal actual) {
        assertEquals(0, new BigDecimal(expected).compareTo(actual),
                "expected " + expected + " but was " + actual);
    }

    @Test
    void extensionFunctionIsCalledAsStaticMethod() throws NoSuchMethodException {
        String header = RateRepositoryExtensionsKt.formattedHeader(new JavaRateRepository());
        assertEquals("[PROVIDER: FX-RISK-25]", header);
        Method method = RateRepositoryExtensionsKt.class
                .getMethod("formattedHeader", JavaRateRepository.class);
        assertTrue(Modifier.isStatic(method.getModifiers()));
    }

    @Test
    void defaultArgumentsAreAvailableAsOverloads() {
        try (var service = new CurrencyRiskProcessor(new InstantRepository())) {
            List<BigDecimal> result = service.convertBatchAsync(REQUESTS).join();
            assertEquals(2, result.size());
            assertValue("90.90", result.get(0));
            assertValue("10.10", result.get(1));
        }
    }

    @Test
    void explicitFallbackRateAndTierAreSupported() {
        try (var service = new CurrencyRiskProcessor(new InstantRepository())) {
            var withFallback = service.convertBatchAsync(REQUESTS, new BigDecimal("2")).join();
            assertValue("20.20", withFallback.get(1));
            var withTier = service.convertBatchAsync(REQUESTS, new BigDecimal("3"), "VIP").join();
            assertValue("30.30", withTier.get(1));
        }
    }

    @Test
    void overloadsExistForEveryDefaultArgument() {
        Set<Integer> parameterCounts = Arrays.stream(CurrencyRiskProcessor.class.getMethods())
                .filter(method -> method.getName().equals("convertBatchAsync"))
                .filter(method -> !method.getName().contains("$"))
                .filter(method -> !Modifier.isStatic(method.getModifiers()))
                .map(Method::getParameterCount)
                .collect(Collectors.toSet());
        assertEquals(Set.of(1, 2, 3), parameterCounts);
    }

    @Test
    void nonPositiveFallbackRateIsRejectedSynchronously() {
        try (var service = new CurrencyRiskProcessor(new InstantRepository())) {
            assertThrows(IllegalArgumentException.class,
                    () -> service.convertBatchAsync(REQUESTS, BigDecimal.ZERO));
            assertThrows(IllegalArgumentException.class,
                    () -> service.convertBatchAsync(REQUESTS, new BigDecimal("-1")));
        }
    }

    @Test
    void facadeDeclaresTheException() throws NoSuchMethodException {
        Method method = CurrencyRiskProcessor.class
                .getMethod("convertBatchAsync", List.class, BigDecimal.class, String.class);
        assertEquals(List.of(IllegalArgumentException.class),
                Arrays.asList(method.getExceptionTypes()));
    }

    @Test
    void noCompanionObjectIsNeeded() {
        assertThrows(NoSuchFieldException.class,
                () -> CurrencyRiskProcessor.class.getField("Companion"));
        assertThrows(NoSuchFieldException.class,
                () -> RateRepositoryExtensionsKt.class.getField("Companion"));
    }

    @Test
    void repositoryFailureCompletesFutureExceptionally() {
        var failing = new JavaRateRepository() {
            @Override
            public BigDecimal findExchangeRate(String from, String to) {
                throw new IllegalStateException("database down");
            }
        };
        try (var service = new CurrencyRiskProcessor(failing)) {
            var future = service.convertBatchAsync(REQUESTS);
            var ex = assertThrows(CompletionException.class, future::join);
            assertInstanceOf(IllegalStateException.class, ex.getCause());
        }
    }

    @Test
    void closeCanBeCalledTwice() {
        var service = new CurrencyRiskProcessor(new InstantRepository());
        service.close();
        service.close();
    }
}
