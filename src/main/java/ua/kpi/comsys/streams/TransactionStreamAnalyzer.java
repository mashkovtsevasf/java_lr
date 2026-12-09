package ua.kpi.comsys.streams;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Gatherer;
import java.util.stream.Gatherers;
import java.util.stream.Stream;

public class TransactionStreamAnalyzer {

    public Optional<Transaction> findFirstHighValueTransaction(
            Stream<Transaction> stream, BigDecimal threshold) {
        require(stream, "stream");
        require(threshold, "threshold");
        // skip everything up to the first transaction above the threshold
        return stream
                .filter(TransactionStreamAnalyzer::hasAmount)
                .dropWhile(t -> t.amount().compareTo(threshold) <= 0)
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

    public List<List<Transaction>> processBatches(
            Stream<Transaction> stream, int batchSize, int maxBatches) {
        require(stream, "stream");
        if (batchSize <= 0) {
            throw new IllegalArgumentException("batchSize must be greater than 0");
        }
        if (maxBatches <= 0) {
            throw new IllegalArgumentException("maxBatches must be greater than 0");
        }
        return stream.gather(batches(batchSize, maxBatches)).toList();
    }

    // Groups elements into fixed-size batches and stops the upstream after maxBatches.
    static Gatherer<Transaction, ?, List<Transaction>> batches(int batchSize, int maxBatches) {
        return Gatherer.ofSequential(
                BatchState::new,
                Gatherer.Integrator.<BatchState, Transaction, List<Transaction>>of(
                        (state, element, downstream) -> {
                            state.current.add(element);
                            if (state.current.size() < batchSize) {
                                return true;
                            }
                            List<Transaction> batch = new ArrayList<>(state.current);
                            state.current.clear();
                            state.emitted++;
                            return downstream.push(batch) && state.emitted < maxBatches;
                        }),
                (state, downstream) -> {
                    if (!state.current.isEmpty()) {
                        downstream.push(new ArrayList<>(state.current));
                    }
                });
    }

    private static final class BatchState {
        private final List<Transaction> current = new ArrayList<>();
        private int emitted;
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
