package ua.kpi.comsys.polyglot.java;

import java.math.BigDecimal;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import org.jspecify.annotations.Nullable;

public class JavaProductRepository {

    private static final int MIN_DELAY_MS = 150;
    private static final int MAX_DELAY_MS = 250;

    private final Map<Long, BigDecimal> basePrices;

    public JavaProductRepository() {
        this(Map.of(
                101L, new BigDecimal("1299.99"),
                102L, new BigDecimal("349.50"),
                103L, new BigDecimal("89.90"),
                104L, new BigDecimal("2499.00"),
                105L, new BigDecimal("15.75")));
    }

    public JavaProductRepository(Map<Long, BigDecimal> basePrices) {
        this.basePrices = Map.copyOf(basePrices);
    }

    public @Nullable BigDecimal findBasePrice(long productId) {
        try {
            Thread.sleep(ThreadLocalRandom.current().nextInt(MIN_DELAY_MS, MAX_DELAY_MS + 1));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return null;
        }
        return basePrices.get(productId);
    }

    public String getStoreLocation() {
        return "KPI-COMSYS-MAIN";
    }
}
