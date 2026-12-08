package ua.kpi.comsys.java;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import ua.kpi.comsys.polyglot.java.JavaProductRepository;
import ua.kpi.comsys.polyglot.java.PricingSummary;
import ua.kpi.comsys.polyglot.kotlin.ProductCatalogOptimizer;
import ua.kpi.comsys.polyglot.kotlin.ProductRepositoryExtensionsKt;

class JavaInteropTest {

    private final JavaProductRepository repository =
            new JavaProductRepository(Map.of(1L, new BigDecimal("20.00"), 2L, new BigDecimal("30.00")));

    @Test
    void callsKotlinExtensionAsStaticMethod() {
        assertEquals("<< STORE: KPI-COMSYS-MAIN >>", ProductRepositoryExtensionsKt.storeHeader(repository));
    }

    @Test
    void createsServiceThroughJvmStaticFactoryWithoutCompanion() {
        try (ProductCatalogOptimizer service = ProductCatalogOptimizer.create(repository)) {
            assertEquals("ALL", ProductCatalogOptimizer.DEFAULT_CATEGORY);
        }
    }

    @Test
    @Timeout(3)
    void callsFacadeWithDefaultPriceOverload() {
        try (ProductCatalogOptimizer service = ProductCatalogOptimizer.create(repository)) {
            CompletableFuture<PricingSummary> future = service.calculateBatchValueAsync(List.of(1L, 2L, 3L));

            PricingSummary summary = future.join();

            assertEquals(3, summary.processedCount());
            assertEquals(new BigDecimal("60.00"), summary.totalCatalogValue());
        }
    }

    @Test
    @Timeout(3)
    void callsFacadeWithExplicitDefaultPrice() {
        try (ProductCatalogOptimizer service = ProductCatalogOptimizer.create(repository)) {
            PricingSummary summary = service.calculateBatchValueAsync(List.of(3L, 4L), new BigDecimal("0.50")).join();

            assertEquals(new BigDecimal("1.00"), summary.totalCatalogValue());
        }
    }

    @Test
    void facadeThrowsIllegalArgumentException() {
        try (ProductCatalogOptimizer service = ProductCatalogOptimizer.create(repository)) {
            assertThrows(IllegalArgumentException.class, () -> service.calculateBatchValueAsync(List.of(0L)));
        }
    }

    @Test
    void passesJavaRecordsAcrossLanguageBoundary() {
        PricingSummary summary = new PricingSummary(1, BigDecimal.ONE, List.of("A"));

        assertEquals(new PricingSummary(1, BigDecimal.ONE, List.of("A")), summary);
    }
}
