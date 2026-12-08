package ua.kpi.comsys.java;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import ua.kpi.comsys.polyglot.java.JavaProductRepository;
import ua.kpi.comsys.polyglot.java.PricingSummary;
import ua.kpi.comsys.polyglot.kotlin.ProductCatalogOptimizer;
import ua.kpi.comsys.polyglot.kotlin.ProductRepositoryExtensionsKt;

public class HybridApp {

    public static void main(String[] args) {
        System.out.println("=== Java 25 - Kotlin Polyglot Interop Application ===");

        var repo = new JavaProductRepository();

        String badge = ProductRepositoryExtensionsKt.storeHeader(repo);
        System.out.println("Extension Result: " + badge);

        try (var service = ProductCatalogOptimizer.create(repo)) {
            CompletableFuture<PricingSummary> future =
                    service.calculateBatchValueAsync(List.of(101L, 102L, 103L, 104L, 105L, 999L));

            var result = future.join();
            System.out.println("Processed result; " + result);
        }
    }
}
