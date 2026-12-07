package ua.kpi.comsys.vthreads;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class ScoringEngineTest {

    private static final CreditRequest REQUEST = new CreditRequest("1234567890", new BigDecimal("25000.00"), 36);

    static Stream<Arguments> engines() {
        return Stream.of(
                Arguments.of("thread pool", (Function<List<CreditAgency>, AbstractScoringEngine>) ThreadPoolScoringEngine::new),
                Arguments.of("completable future", (Function<List<CreditAgency>, AbstractScoringEngine>) CompletableFutureScoringEngine::new),
                Arguments.of("virtual threads", (Function<List<CreditAgency>, AbstractScoringEngine>) VirtualThreadScoringEngine::new));
    }

    private static CreditAgency fixed(String name, int score, boolean blacklisted) {
        return request -> new RiskScore(name, score, blacklisted);
    }

    private static CreditAgency slow(String name, int score, long delayMs) {
        return request -> {
            try {
                Thread.sleep(delayMs);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new AgencyUnavailableException("interrupted", e);
            }
            return new RiskScore(name, score, false);
        };
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("engines")
    void approvesWhenAverageReachesThreshold(String name, Function<List<CreditAgency>, AbstractScoringEngine> factory) {
        List<CreditAgency> agencies = List.of(fixed("A", 700, false), fixed("B", 650, false), fixed("C", 600, false));

        try (AbstractScoringEngine engine = factory.apply(agencies)) {
            ScoringVerdict verdict = engine.evaluateRequest(REQUEST);

            assertEquals(650, verdict.finalScore());
            assertTrue(verdict.approved());
            assertSame(REQUEST, verdict.request());
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("engines")
    void rejectsWhenAverageIsBelowThreshold(String name, Function<List<CreditAgency>, AbstractScoringEngine> factory) {
        List<CreditAgency> agencies = List.of(fixed("A", 650, false), fixed("B", 650, false), fixed("C", 649, false));

        try (AbstractScoringEngine engine = factory.apply(agencies)) {
            ScoringVerdict verdict = engine.evaluateRequest(REQUEST);

            assertEquals(649, verdict.finalScore());
            assertFalse(verdict.approved());
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("engines")
    void blacklistResetsScoreAndRejects(String name, Function<List<CreditAgency>, AbstractScoringEngine> factory) {
        List<CreditAgency> agencies = List.of(fixed("A", 850, false), fixed("B", 850, true), fixed("C", 850, false));

        try (AbstractScoringEngine engine = factory.apply(agencies)) {
            ScoringVerdict verdict = engine.evaluateRequest(REQUEST);

            assertEquals(0, verdict.finalScore());
            assertFalse(verdict.approved());
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("engines")
    void generatesTraceIdWithPrefixAndUuid(String name, Function<List<CreditAgency>, AbstractScoringEngine> factory) {
        try (AbstractScoringEngine engine = factory.apply(List.of(fixed("A", 700, false)))) {
            String traceId = engine.evaluateRequest(REQUEST).traceId();

            assertTrue(traceId.startsWith("TRACE-FIN-"));
            assertDoesNotThrow(() -> UUID.fromString(traceId.substring("TRACE-FIN-".length())));
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("engines")
    void validatesBeforeCallingAgencies(String name, Function<List<CreditAgency>, AbstractScoringEngine> factory) {
        AtomicInteger calls = new AtomicInteger();
        CreditAgency counting = request -> {
            calls.incrementAndGet();
            return new RiskScore("A", 700, false);
        };

        try (AbstractScoringEngine engine = factory.apply(List.of(counting))) {
            assertThrows(IllegalArgumentException.class, () -> engine.evaluateRequest(null));
            assertThrows(IllegalArgumentException.class,
                    () -> engine.evaluateRequest(new CreditRequest("12", BigDecimal.TEN, 0)));
            assertEquals(0, calls.get());
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("engines")
    void propagatesAgencyFailure(String name, Function<List<CreditAgency>, AbstractScoringEngine> factory) {
        CreditAgency broken = request -> {
            throw new IllegalStateException("connection reset");
        };

        try (AbstractScoringEngine engine = factory.apply(List.of(fixed("A", 700, false), broken))) {
            AgencyUnavailableException e =
                    assertThrows(AgencyUnavailableException.class, () -> engine.evaluateRequest(REQUEST));
            assertTrue(e.getMessage().contains("connection reset"));
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("engines")
    @Timeout(2)
    void queriesAgenciesInParallel(String name, Function<List<CreditAgency>, AbstractScoringEngine> factory) {
        List<CreditAgency> agencies = List.of(slow("A", 700, 300), slow("B", 700, 300), slow("C", 700, 300));

        try (AbstractScoringEngine engine = factory.apply(agencies)) {
            ScoringVerdict verdict = engine.evaluateRequest(REQUEST);

            assertTrue(verdict.processingTimeMs() >= 300, "took " + verdict.processingTimeMs());
            assertTrue(verdict.processingTimeMs() < 600, "took " + verdict.processingTimeMs());
        }
    }

    @Test
    void virtualThreadEngineRunsAgenciesOnVirtualThreads() {
        assertEquals(Set.of(true), threadKinds(new VirtualThreadScoringEngine(recordingAgencies())));
    }

    @Test
    void threadPoolEngineRunsAgenciesOnPlatformThreads() {
        assertEquals(Set.of(false), threadKinds(new ThreadPoolScoringEngine(recordingAgencies())));
    }

    @Test
    void completableFutureEngineRunsAgenciesOnPlatformThreads() {
        assertEquals(Set.of(false), threadKinds(new CompletableFutureScoringEngine(recordingAgencies())));
    }

    private final Set<Boolean> virtualFlags = ConcurrentHashMap.newKeySet();

    private List<CreditAgency> recordingAgencies() {
        List<CreditAgency> agencies = new ArrayList<>();
        for (String agencyName : List.of("A", "B", "C")) {
            agencies.add(request -> {
                virtualFlags.add(Thread.currentThread().isVirtual());
                return new RiskScore(agencyName, 700, false);
            });
        }
        return agencies;
    }

    private Set<Boolean> threadKinds(AbstractScoringEngine engine) {
        try (engine) {
            engine.evaluateRequest(REQUEST);
        }
        return virtualFlags;
    }

    @Test
    @Timeout(10)
    void virtualThreadEngineHandlesThousandsOfConcurrentRequests() throws Exception {
        List<CreditAgency> agencies = List.of(slow("A", 700, 300), slow("B", 700, 300), slow("C", 700, 300));

        try (VirtualThreadScoringEngine engine = new VirtualThreadScoringEngine(agencies);
             ExecutorService clients = Executors.newVirtualThreadPerTaskExecutor()) {
            List<Future<ScoringVerdict>> futures = new ArrayList<>();
            for (int i = 0; i < 5_000; i++) {
                futures.add(clients.submit(() -> engine.evaluateRequest(REQUEST)));
            }
            for (Future<ScoringVerdict> future : futures) {
                assertTrue(future.get().approved());
            }
        }
    }
}
