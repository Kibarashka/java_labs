package ua.kpi.comsys.vthreads;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Future;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

public class ThreadPoolScoringEngine extends AbstractScoringEngine {

    public static final int DEFAULT_POOL_SIZE = 10;

    private final ThreadPoolExecutor executor;

    public ThreadPoolScoringEngine(List<CreditAgency> agencies) {
        this(agencies, DEFAULT_POOL_SIZE);
    }

    public ThreadPoolScoringEngine(List<CreditAgency> agencies, int poolSize) {
        super(agencies);
        if (poolSize <= 0) {
            throw new IllegalArgumentException("poolSize must be greater than 0");
        }
        this.executor = new ThreadPoolExecutor(
                poolSize, poolSize,
                0L, TimeUnit.MILLISECONDS,
                new LinkedBlockingQueue<>(),
                Thread.ofPlatform().name("scoring-pool-", 0).factory());
    }

    @Override
    protected List<RiskScore> collectScores(CreditRequest request) {
        List<Callable<RiskScore>> tasks = agencies.stream()
                .<Callable<RiskScore>>map(agency -> () -> agency.assess(request))
                .toList();
        try {
            List<RiskScore> scores = new ArrayList<>(tasks.size());
            for (Future<RiskScore> future : executor.invokeAll(tasks)) {
                scores.add(future.get());
            }
            return scores;
        } catch (InterruptedException e) {
            throw interrupted(e);
        } catch (ExecutionException e) {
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
