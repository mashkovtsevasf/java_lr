package ua.kpi.comsys.streams;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.stream.Gatherers;
import java.util.stream.Stream;

public class TransactionStreamAnalyzer {

    public Optional<Transaction> findFirstHighValueTransaction(
            Stream<Transaction> stream, BigDecimal threshold) {
        require(stream, "stream");
        require(threshold, "threshold");
        return stream
                .filter(TransactionStreamAnalyzer::hasAmount)
                .filter(t -> t.amount().compareTo(threshold) > 0)
                .findFirst();
    }

    // Running total is computed lazily, so an infinite stream stops at the first overrun.
    public List<Transaction> takeTransactionsUntilBudgetExceeded(
            Stream<Transaction> stream, BigDecimal maxBudget) {
        require(stream, "stream");
        require(maxBudget, "maxBudget");
        return stream
                .filter(TransactionStreamAnalyzer::hasAmount)
                .gather(Gatherers.scan(
                        () -> new Running(null, BigDecimal.ZERO),
                        (running, t) -> new Running(t, running.total().add(t.amount()))))
                .takeWhile(running -> running.total().compareTo(maxBudget) <= 0)
                .map(Running::transaction)
                .toList();
    }

    private static void require(Object value, String name) {
        if (value == null) {
            throw new IllegalArgumentException(name + " cannot be null");
        }
    }

    private static boolean hasAmount(Transaction transaction) {
        return transaction != null && transaction.amount() != null;
    }

    private record Running(Transaction transaction, BigDecimal total) {
    }
}
