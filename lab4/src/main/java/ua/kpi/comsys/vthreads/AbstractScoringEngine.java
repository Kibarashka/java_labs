package ua.kpi.comsys.vthreads;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutionException;

public abstract class AbstractScoringEngine implements FinancialScoringEngine, AutoCloseable {

    static final int APPROVAL_THRESHOLD = 650;

    protected final List<CreditAgency> agencies;

    protected AbstractScoringEngine(List<CreditAgency> agencies) {
        if (agencies == null || agencies.isEmpty()) {
            throw new IllegalArgumentException("agencies cannot be null or empty");
        }
        this.agencies = List.copyOf(agencies);
    }

    @Override
    public final ScoringVerdict evaluateRequest(CreditRequest request) {
        CreditRequestValidator.validate(request);
        long start = System.nanoTime();

        List<RiskScore> scores = collectScores(request);

        long elapsedMs = (System.nanoTime() - start) / 1_000_000;
        return buildVerdict(request, scores, elapsedMs);
    }

    protected abstract List<RiskScore> collectScores(CreditRequest request);

    @Override
    public void close() {
    }

    static ScoringVerdict buildVerdict(CreditRequest request, List<RiskScore> scores, long elapsedMs) {
        String traceId = "TRACE-FIN-" + UUID.randomUUID();
        boolean blacklisted = scores.stream().anyMatch(RiskScore::isBlacklisted);
        if (blacklisted) {
            return new ScoringVerdict(traceId, request, 0, false, elapsedMs);
        }
        int finalScore = scores.stream().mapToInt(RiskScore::score).sum() / scores.size();
        return new ScoringVerdict(traceId, request, finalScore, finalScore >= APPROVAL_THRESHOLD, elapsedMs);
    }

    protected static AgencyUnavailableException unwrap(Throwable error) {
        Throwable cause = error;
        while ((cause instanceof ExecutionException || cause instanceof CompletionException)
                && cause.getCause() != null) {
            cause = cause.getCause();
        }
        if (cause instanceof AgencyUnavailableException agencyError) {
            return agencyError;
        }
        return new AgencyUnavailableException("Agency call failed: " + cause.getMessage(), cause);
    }

    protected static AgencyUnavailableException interrupted(InterruptedException e) {
        Thread.currentThread().interrupt();
        return new AgencyUnavailableException("Scoring was interrupted", e);
    }
}
