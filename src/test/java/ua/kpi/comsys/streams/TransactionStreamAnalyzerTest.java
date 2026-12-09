package ua.kpi.comsys.streams;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

class TransactionStreamAnalyzerTest {

    private static final LocalDateTime TIME = LocalDateTime.of(2025, 5, 1, 12, 0);

    private final TransactionStreamAnalyzer analyzer = new TransactionStreamAnalyzer();

    private static Transaction tx(String id, long amount) {
        return new Transaction(id, "books", BigDecimal.valueOf(amount), TIME);
    }

    private static Stream<Transaction> counting() {
        return Stream.iterate(1L, n -> n + 1).map(n -> tx("t" + n, n));
    }

    @Test
    @Timeout(2)
    void firstHighValueInInfiniteStream() {
        var result = analyzer.findFirstHighValueTransaction(counting(), BigDecimal.valueOf(100));
        assertEquals(Optional.of(tx("t101", 101)), result);
    }

    @Test
    @Timeout(2)
    void firstHighValueWorksWithGenerate() {
        var calls = new AtomicInteger();
        Stream<Transaction> stream = Stream.generate(() -> tx("t", calls.incrementAndGet()));
        var result = analyzer.findFirstHighValueTransaction(stream, BigDecimal.valueOf(5));
        assertEquals(Optional.of(tx("t", 6)), result);
        assertEquals(6, calls.get());
    }

    @Test
    void thresholdIsExclusive() {
        var result = analyzer.findFirstHighValueTransaction(
                Stream.of(tx("a", 100)), BigDecimal.valueOf(100));
        assertEquals(Optional.empty(), result);
    }

    @Test
    void emptyWhenNothingMatchesInFiniteStream() {
        var result = analyzer.findFirstHighValueTransaction(
                Stream.of(tx("a", 1), tx("b", 2)), BigDecimal.valueOf(100));
        assertTrue(result.isEmpty());
    }

    @Test
    void firstHighValueSkipsNullsAndMissingAmounts() {
        var broken = new Transaction("x", "books", null, TIME);
        var stream = Arrays.asList(null, broken, tx("ok", 500)).stream();
        var result = analyzer.findFirstHighValueTransaction(stream, BigDecimal.valueOf(100));
        assertEquals(Optional.of(tx("ok", 500)), result);
    }

    @Test
    void firstHighValueRejectsNullStream() {
        assertThrows(IllegalArgumentException.class,
                () -> analyzer.findFirstHighValueTransaction(null, BigDecimal.ONE));
    }

    @Test
    void firstHighValueRejectsNullThreshold() {
        assertThrows(IllegalArgumentException.class,
                () -> analyzer.findFirstHighValueTransaction(Stream.of(tx("a", 1)), null));
    }


    @Test
    @Timeout(2)
    void budgetStopsInfiniteStream() {
        var result = analyzer.takeTransactionsUntilBudgetExceeded(
                Stream.generate(() -> tx("t", 10)), BigDecimal.valueOf(55));
        assertEquals(5, result.size());
    }

    @Test
    @Timeout(2)
    void budgetEqualToTotalIsNotExceeded() {
        var result = analyzer.takeTransactionsUntilBudgetExceeded(
                Stream.generate(() -> tx("t", 10)), BigDecimal.valueOf(50));
        assertEquals(5, result.size());
    }

    @Test
    void budgetExceededByFirstTransactionGivesEmptyList() {
        var result = analyzer.takeTransactionsUntilBudgetExceeded(
                Stream.of(tx("a", 100)), BigDecimal.valueOf(5));
        assertTrue(result.isEmpty());
    }

    @Test
    void finiteStreamUnderBudgetIsTakenWhole() {
        var result = analyzer.takeTransactionsUntilBudgetExceeded(
                Stream.of(tx("a", 1), tx("b", 2), tx("c", 3)), BigDecimal.valueOf(100));
        assertEquals(List.of(tx("a", 1), tx("b", 2), tx("c", 3)), result);
    }

    @Test
    void budgetOfEmptyStream() {
        assertTrue(analyzer.takeTransactionsUntilBudgetExceeded(
                Stream.empty(), BigDecimal.TEN).isEmpty());
    }

    @Test
    void budgetSkipsNullsAndMissingAmounts() {
        var broken = new Transaction("x", "books", null, TIME);
        var stream = Arrays.asList(tx("a", 10), null, broken, tx("b", 20)).stream();
        var result = analyzer.takeTransactionsUntilBudgetExceeded(stream, BigDecimal.valueOf(100));
        assertEquals(List.of(tx("a", 10), tx("b", 20)), result);
    }

    @Test
    void budgetRejectsNullStream() {
        assertThrows(IllegalArgumentException.class,
                () -> analyzer.takeTransactionsUntilBudgetExceeded(null, BigDecimal.ONE));
    }

    @Test
    void budgetRejectsNullBudget() {
        assertThrows(IllegalArgumentException.class,
                () -> analyzer.takeTransactionsUntilBudgetExceeded(Stream.of(tx("a", 1)), null));
    }
}
