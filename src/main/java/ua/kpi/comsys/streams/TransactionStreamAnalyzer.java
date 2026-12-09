package ua.kpi.comsys.streams;

import java.math.BigDecimal;
import java.util.Optional;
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

    private static void require(Object value, String name) {
        if (value == null) {
            throw new IllegalArgumentException(name + " cannot be null");
        }
    }

    private static boolean hasAmount(Transaction transaction) {
        return transaction != null && transaction.amount() != null;
    }
}
