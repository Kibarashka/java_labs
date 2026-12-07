package ua.kpi.comsys.vthreads;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

public class CompletableFutureScoringEngine extends AbstractScoringEngine {

    public static final int DEFAULT_POOL_SIZE = 10;

    private final ExecutorService executor;

    public CompletableFutureScoringEngine(List<CreditAgency> agencies) {
        this(agencies, DEFAULT_POOL_SIZE);
    }

    public CompletableFutureScoringEngine(List<CreditAgency> agencies, int poolSize) {
        super(agencies);
        if (poolSize <= 0) {
            throw new IllegalArgumentException("poolSize must be greater than 0");
        }
        this.executor = Executors.newFixedThreadPool(poolSize, Thread.ofPlatform().name("scoring-cf-", 0).factory());
    }

    @Override
    protected List<RiskScore> collectScores(CreditRequest request) {
        List<CompletableFuture<RiskScore>> futures = agencies.stream()
                .map(agency -> CompletableFuture.supplyAsync(() -> agency.assess(request), executor))
                .toList();
        try {
            return CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new))
                    .thenApply(ignored -> futures.stream().map(CompletableFuture::join).toList())
                    .join();
        } catch (CompletionException e) {
            throw unwrap(e);
        }
    }

    @Override
    public void close() {
        executor.shutdown();
        try {
            if (!executor.awaitTermination(5, TimeUnit.SECONDS)) {
                executor.shutdownNow();
            }
        } catch (InterruptedException e) {
            executor.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }
}
