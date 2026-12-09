package ua.kpi.comsys.polyglot.kotlin

import java.math.BigDecimal
import java.util.concurrent.CompletionException
import java.util.concurrent.CopyOnWriteArrayList
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import ua.kpi.comsys.polyglot.java.ConversionRequest
import ua.kpi.comsys.polyglot.java.JavaRateRepository
import ua.kpi.comsys.polyglot.java.RateFeePolicy

@Timeout(15)
class CurrencyRiskProcessorTest {

    private class FakeRepository(
        private val rates: Map<String, BigDecimal> = mapOf("USD/EUR" to BigDecimal("0.90")),
        private val delayMs: Long = 0,
    ) : JavaRateRepository() {
        val virtualFlags = CopyOnWriteArrayList<Boolean>()
        val tiers = CopyOnWriteArrayList<String>()

        override fun findExchangeRate(from: String, to: String): BigDecimal? {
            virtualFlags.add(Thread.currentThread().isVirtual)
            if (delayMs > 0) Thread.sleep(delayMs)
            return rates["$from/$to"]
        }

        override fun getFeePolicy(clientTier: String): RateFeePolicy {
            tiers.add(clientTier)
            return super.getFeePolicy(clientTier)
        }
    }

    private fun request(from: String, to: String, amount: String) =
        ConversionRequest(from, to, BigDecimal(amount))

    private fun assertValue(expected: String, actual: BigDecimal) = assertEquals(
        0, BigDecimal(expected).compareTo(actual), "expected $expected but was $actual")

    @Test
    fun knownRateIsConvertedWithFee() = runBlocking {
        CurrencyRiskProcessor(FakeRepository()).use { processor ->
            val result = processor.processBatchConversions(
                listOf(request("USD", "EUR", "100")), BigDecimal.ONE)
            assertValue("90.90", result.single())
        }
    }

    @Test
    fun unknownRateFallsBackToFallbackRate() = runBlocking {
        CurrencyRiskProcessor(FakeRepository()).use { processor ->
            val result = processor.processBatchConversions(
                listOf(request("USD", "JPY", "10")), BigDecimal("2"))
            assertValue("20.20", result.single())
        }
    }

    @Test
    fun resultKeepsTheOrderOfRequests() = runBlocking {
        CurrencyRiskProcessor(FakeRepository()).use { processor ->
            val result = processor.processBatchConversions(
                listOf(
                    request("USD", "EUR", "100"),
                    request("USD", "JPY", "10"),
                    request("USD", "EUR", "200"),
                ),
                BigDecimal.ONE)
            assertEquals(3, result.size)
            assertValue("90.90", result[0])
            assertValue("10.10", result[1])
            assertValue("181.80", result[2])
        }
    }

    @Test
    fun emptyBatchGivesEmptyResult() = runBlocking {
        CurrencyRiskProcessor(FakeRepository()).use { processor ->
            assertTrue(processor.processBatchConversions(emptyList(), BigDecimal.ONE).isEmpty())
        }
    }

    @Test
    fun requestsRunInParallelOnVirtualThreads() = runBlocking {
        val repository = FakeRepository(delayMs = 100)
        CurrencyRiskProcessor(repository).use { processor ->
            val requests = List(20) { request("USD", "EUR", "10") }
            val start = System.nanoTime()
            val result = processor.processBatchConversions(requests, BigDecimal.ONE)
            val elapsedMs = (System.nanoTime() - start) / 1_000_000

            assertEquals(20, result.size)
            assertTrue(elapsedMs < 1_000, "sequential execution would take 2000 ms, got $elapsedMs")
            assertEquals(20, repository.virtualFlags.size)
            assertTrue(repository.virtualFlags.all { it })
        }
    }

    @Test
    fun clientTierIsPassedToTheRepository() = runBlocking {
        val repository = FakeRepository()
        CurrencyRiskProcessor(repository).use { processor ->
            processor.processBatchConversions(listOf(request("USD", "EUR", "1")), BigDecimal.ONE)
            processor.processBatchConversions(
                listOf(request("USD", "EUR", "1")), BigDecimal.ONE, "VIP")
            assertEquals(listOf("STANDARD", "VIP"), repository.tiers)
        }
    }

    @Test
    fun repositoryFailureIsPropagated() {
        val failing = object : JavaRateRepository() {
            override fun findExchangeRate(from: String, to: String): BigDecimal? =
                throw IllegalStateException("database down")
        }
        CurrencyRiskProcessor(failing).use { processor ->
            assertThrows(IllegalStateException::class.java) {
                runBlocking {
                    processor.processBatchConversions(
                        listOf(request("USD", "EUR", "1")), BigDecimal.ONE)
                }
            }
        }
    }

    @Test
    fun asyncFacadeReturnsTheSameValues() {
        CurrencyRiskProcessor(FakeRepository()).use { processor ->
            val result = processor.convertBatchAsync(
                listOf(request("USD", "EUR", "100"), request("USD", "JPY", "10"))).join()
            assertValue("90.90", result[0])
            assertValue("10.10", result[1])
        }
    }

    @Test
    fun asyncFacadeRejectsNonPositiveFallbackRate() {
        CurrencyRiskProcessor(FakeRepository()).use { processor ->
            assertThrows(IllegalArgumentException::class.java) {
                processor.convertBatchAsync(emptyList(), BigDecimal.ZERO)
            }
        }
    }

    @Test
    fun asyncFailureCompletesTheFutureExceptionally() {
        val failing = object : JavaRateRepository() {
            override fun findExchangeRate(from: String, to: String): BigDecimal? =
                throw IllegalStateException("database down")
        }
        CurrencyRiskProcessor(failing).use { processor ->
            val future = processor.convertBatchAsync(listOf(request("USD", "EUR", "1")))
            val error = assertThrows(CompletionException::class.java) { future.join() }
            assertTrue(error.cause is IllegalStateException)
        }
    }

    @Test
    fun extensionFunctionBuildsHeader() {
        assertEquals("[PROVIDER: FX-RISK-25]", JavaRateRepository().formattedHeader())
    }
}
