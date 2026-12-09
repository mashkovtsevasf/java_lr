package ua.kpi.comsys.polyglot.kotlin

import java.math.BigDecimal
import java.util.concurrent.CompletableFuture
import java.util.concurrent.Executors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.future.future
import ua.kpi.comsys.polyglot.java.ConversionRequest
import ua.kpi.comsys.polyglot.java.JavaRateRepository

class CurrencyRiskProcessor(
    private val repository: JavaRateRepository,
) : AutoCloseable {

    // Coroutines run on virtual threads, so blocking repository calls do not hold OS threads.
    private val loomDispatcher = Executors.newVirtualThreadPerTaskExecutor().asCoroutineDispatcher()

    private val scope = CoroutineScope(SupervisorJob() + loomDispatcher)

    suspend fun processBatchConversions(
        requests: List<ConversionRequest>,
        fallbackRate: BigDecimal,
        clientTier: String = "STANDARD",
    ): List<BigDecimal> = coroutineScope {
        val feePolicy = repository.getFeePolicy(clientTier)
        val feeMultiplier = BigDecimal.ONE.add(feePolicy.feePercent())

        requests.map { req ->
            async(loomDispatcher) {
                val rate: BigDecimal =
                    repository.findExchangeRate(req.sourceCurrency(), req.targetCurrency())
                        ?: fallbackRate
                req.amount().multiply(rate).multiply(feeMultiplier)
            }
        }.awaitAll()
    }

    // Java-friendly facade: default arguments become overloads and the exception is declared.
    @JvmOverloads
    @Throws(IllegalArgumentException::class)
    fun convertBatchAsync(
        requests: List<ConversionRequest>,
        fallbackRate: BigDecimal = BigDecimal.ONE,
        clientTier: String = "STANDARD",
    ): CompletableFuture<List<BigDecimal>> {
        require(fallbackRate.signum() > 0) { "Fallback rate must be positive" }
        return scope.future { processBatchConversions(requests, fallbackRate, clientTier) }
    }

    override fun close() {
        scope.cancel()
        loomDispatcher.close()
    }
}
