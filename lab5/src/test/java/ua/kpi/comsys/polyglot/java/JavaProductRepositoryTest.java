package ua.kpi.comsys.polyglot.java;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class JavaProductRepositoryTest {

    private final JavaProductRepository repository = new JavaProductRepository();

    @Test
    void returnsPriceForKnownProductAfterDelay() {
        long start = System.nanoTime();
        BigDecimal price = repository.findBasePrice(101L);
        long elapsedMs = (System.nanoTime() - start) / 1_000_000;

        assertEquals(new BigDecimal("1299.99"), price);
        assertTrue(elapsedMs >= 150, "delay was " + elapsedMs + " ms");
    }

    @Test
    void returnsNullForUnknownProduct() {
        assertNull(repository.findBasePrice(999L));
    }

    @Test
    void returnsStoreLocation() {
        assertEquals("KPI-COMSYS-MAIN", repository.getStoreLocation());
    }

    @Test
    void queryRequiresNonNullFields() {
        assertThrows(NullPointerException.class, () -> new ProductBatchQuery(null, "A"));
        assertThrows(NullPointerException.class, () -> new ProductBatchQuery(List.of(1L), null));
    }

    @Test
    void queryCopiesProductIds() {
        List<Long> ids = new ArrayList<>(List.of(1L, 2L));
        ProductBatchQuery query = new ProductBatchQuery(ids, "A");

        ids.add(3L);

        assertEquals(List.of(1L, 2L), query.productIds());
    }
}
