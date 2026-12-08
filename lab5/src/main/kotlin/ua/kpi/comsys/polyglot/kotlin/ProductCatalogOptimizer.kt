package ua.kpi.comsys.polyglot.kotlin

import java.math.BigDecimal
import java.util.concurrent.CompletableFuture
import java.util.concurrent.Executors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExecutorCoroutineDispatcher
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.future.future
import ua.kpi.comsys.polyglot.java.JavaProductRepository
import ua.kpi.comsys.polyglot.java.PricingSummary
import ua.kpi.comsys.polyglot.java.ProductBatchQuery

class ProductCatalogOptimizer(
    private val repository: JavaProductRepository
) : AutoCloseable {

    private val LoomDispatcher: ExecutorCoroutineDispatcher =
        Executors.newVirtualThreadPerTaskExecutor().asCoroutineDispatcher()

    private val facadeScope = CoroutineScope(SupervisorJob() + LoomDispatcher)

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

    @JvmOverloads
    @Throws(IllegalArgumentException::class)
    fun calculateBatchValueAsync(
        productIds: List<Long>,
        defaultPrice: BigDecimal = BigDecimal.TEN
    ): CompletableFuture<PricingSummary> {
        require(productIds.all { it > 0 }) { "Product IDs must be positive" }
        require(defaultPrice.signum() >= 0) { "Default price must not be negative" }

        val query = ProductBatchQuery(productIds, DEFAULT_CATEGORY)
        return facadeScope.future { calculateBatchValue(query, defaultPrice) }
    }

    private fun priceOf(productId: Long, defaultPrice: BigDecimal): BigDecimal =
        repository.findBasePrice(productId) ?: defaultPrice

    override fun close() {
        facadeScope.cancel()
        LoomDispatcher.close()
    }

    companion object {
        const val DEFAULT_CATEGORY = "ALL"

        @JvmStatic
        fun create(repository: JavaProductRepository): ProductCatalogOptimizer =
            ProductCatalogOptimizer(repository)
    }
}
