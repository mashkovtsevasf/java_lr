package ua.kpi.comsys.polyglot.kotlin

import java.math.BigDecimal
import java.util.concurrent.Executors
import kotlinx.coroutines.async
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import ua.kpi.comsys.polyglot.java.ConversionRequest
import ua.kpi.comsys.polyglot.java.JavaRateRepository

class CurrencyRiskProcessor(
    private val repository: JavaRateRepository,
) : AutoCloseable {

    // Coroutines run on virtual threads, so blocking repository calls do not hold OS threads.
    private val loomDispatcher = Executors.newVirtualThreadPerTaskExecutor().asCoroutineDispatcher()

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

    override fun close() {
        loomDispatcher.close()
    }
}
