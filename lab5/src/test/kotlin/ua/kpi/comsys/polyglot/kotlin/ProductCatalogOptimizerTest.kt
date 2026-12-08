package ua.kpi.comsys.polyglot.kotlin

import java.math.BigDecimal
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ExecutionException
import kotlin.system.measureTimeMillis
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import ua.kpi.comsys.polyglot.java.JavaProductRepository
import ua.kpi.comsys.polyglot.java.ProductBatchQuery

class ProductCatalogOptimizerTest {

    private val prices = mapOf(
        1L to BigDecimal("100.00"),
        2L to BigDecimal("250.50"),
        3L to BigDecimal("49.50")
    )

    @Test
    fun sumsKnownPrices() = runBlocking {
        ProductCatalogOptimizer(JavaProductRepository(prices)).use { optimizer ->
            val summary = optimizer.calculateBatchValue(ProductBatchQuery(listOf(1L, 2L, 3L), "ELECTRONICS"), BigDecimal.ONE)

            assertEquals(3, summary.processedCount())
            assertEquals(BigDecimal("400.00"), summary.totalCatalogValue())
            assertEquals(listOf("ELECTRONICS"), summary.categories())
        }
    }

    @Test
    fun usesDefaultPriceForUnknownProducts() = runBlocking {
        ProductCatalogOptimizer(JavaProductRepository(prices)).use { optimizer ->
            val summary = optimizer.calculateBatchValue(ProductBatchQuery(listOf(1L, 42L, 43L), "MIXED"), BigDecimal("7.25"))

            assertEquals(3, summary.processedCount())
            assertEquals(BigDecimal("114.50"), summary.totalCatalogValue())
        }
    }

    @Test
    fun returnsZeroForEmptyBatch() = runBlocking {
        ProductCatalogOptimizer(JavaProductRepository(prices)).use { optimizer ->
            val summary = optimizer.calculateBatchValue(ProductBatchQuery(emptyList(), "NONE"), BigDecimal.TEN)

            assertEquals(0, summary.processedCount())
            assertEquals(BigDecimal.ZERO, summary.totalCatalogValue())
        }
    }

    @Test
    @Timeout(3)
    fun loadsPricesInParallel() = runBlocking {
        ProductCatalogOptimizer(JavaProductRepository(prices)).use { optimizer ->
            val ids = (1L..50L).toList()

            val elapsed = measureTimeMillis {
                optimizer.calculateBatchValue(ProductBatchQuery(ids, "BULK"), BigDecimal.ONE)
            }

            assertTrue(elapsed < 1_000, "50 lookups took $elapsed ms")
        }
    }

    @Test
    fun runsRepositoryCallsOnVirtualThreads() = runBlocking {
        val virtualFlags = ConcurrentHashMap.newKeySet<Boolean>()
        val recording = object : JavaProductRepository(prices) {
            override fun findBasePrice(productId: Long): BigDecimal? {
                virtualFlags.add(Thread.currentThread().isVirtual)
                return super.findBasePrice(productId)
            }
        }

        ProductCatalogOptimizer(recording).use { optimizer ->
            optimizer.calculateBatchValue(ProductBatchQuery(listOf(1L, 2L, 3L), "ANY"), BigDecimal.ONE)
        }

        assertEquals(setOf(true), virtualFlags)
    }

    @Test
    fun asyncFacadeUsesDefaultArguments() {
        ProductCatalogOptimizer(JavaProductRepository(prices)).use { optimizer ->
            val summary = optimizer.calculateBatchValueAsync(listOf(1L, 99L)).get()

            assertEquals(BigDecimal("110.00"), summary.totalCatalogValue())
            assertEquals(listOf(ProductCatalogOptimizer.DEFAULT_CATEGORY), summary.categories())
        }
    }

    @Test
    fun asyncFacadeRejectsInvalidArguments() {
        ProductCatalogOptimizer(JavaProductRepository(prices)).use { optimizer ->
            assertThrows(IllegalArgumentException::class.java) {
                optimizer.calculateBatchValueAsync(listOf(1L, -5L))
            }
            assertThrows(IllegalArgumentException::class.java) {
                optimizer.calculateBatchValueAsync(listOf(1L), BigDecimal("-1"))
            }
        }
    }

    @Test
    fun asyncFacadePropagatesRepositoryFailure() {
        val failing = object : JavaProductRepository(prices) {
            override fun findBasePrice(productId: Long): BigDecimal? = throw IllegalStateException("db down")
        }

        ProductCatalogOptimizer(failing).use { optimizer ->
            val error = assertThrows(ExecutionException::class.java) {
                optimizer.calculateBatchValueAsync(listOf(1L)).get()
            }
            assertEquals("db down", error.cause?.message)
        }
    }

    @Test
    fun extensionBuildsStoreHeader() {
        assertEquals("<< STORE: KPI-COMSYS-MAIN >>", JavaProductRepository().storeHeader())
    }
}
