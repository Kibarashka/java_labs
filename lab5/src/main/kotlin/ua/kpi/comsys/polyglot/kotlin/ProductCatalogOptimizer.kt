package ua.kpi.comsys.polyglot.kotlin

import java.math.BigDecimal
import java.util.concurrent.Executors
import kotlinx.coroutines.ExecutorCoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import ua.kpi.comsys.polyglot.java.JavaProductRepository
import ua.kpi.comsys.polyglot.java.PricingSummary
import ua.kpi.comsys.polyglot.java.ProductBatchQuery

class ProductCatalogOptimizer(
    private val repository: JavaProductRepository
) : AutoCloseable {

    private val LoomDispatcher: ExecutorCoroutineDispatcher =
        Executors.newVirtualThreadPerTaskExecutor().asCoroutineDispatcher()

    suspend fun calculateBatchValue(
        query: ProductBatchQuery,
        defaultPrice: BigDecimal
    ): PricingSummary = coroutineScope {
        val prices: List<BigDecimal> = query.productIds()
            .map { id -> async(LoomDispatcher) { priceOf(id, defaultPrice) } }
            .awaitAll()

        val sum = prices.fold(BigDecimal.ZERO) { acc, price -> acc + price }
        PricingSummary(prices.size, sum, listOf(query.categoryFilter()))
    }

    private fun priceOf(productId: Long, defaultPrice: BigDecimal): BigDecimal =
        repository.findBasePrice(productId) ?: defaultPrice

    override fun close() {
        LoomDispatcher.close()
    }
}
