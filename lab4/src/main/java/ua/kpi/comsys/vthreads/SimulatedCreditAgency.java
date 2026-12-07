package ua.kpi.comsys.vthreads;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

public final class SimulatedCreditAgency implements CreditAgency {

    public static final int MIN_DELAY_MS = 300;
    public static final int MAX_DELAY_MS = 700;
    public static final int MIN_SCORE = 300;
    public static final int MAX_SCORE = 850;

    private final String name;
    private final double blacklistProbability;

    public SimulatedCreditAgency(String name, double blacklistProbability) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("name cannot be null or blank");
        }
        if (blacklistProbability < 0.0 || blacklistProbability > 1.0) {
            throw new IllegalArgumentException("blacklistProbability must be in range [0, 1]");
        }
        this.name = name;
        this.blacklistProbability = blacklistProbability;
    }

    public static List<CreditAgency> defaultAgencies() {
        return List.of(
                new SimulatedCreditAgency("BureauCreditHistory", 0.02),
                new SimulatedCreditAgency("BankInternalScoring", 0.01),
                new SimulatedCreditAgency("BlacklistRegistry", 0.05));
    }

    @Override
    public RiskScore assess(CreditRequest request) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        try {
            Thread.sleep(random.nextInt(MIN_DELAY_MS, MAX_DELAY_MS + 1));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AgencyUnavailableException(name + " request was interrupted", e);
        }
        int score = random.nextInt(MIN_SCORE, MAX_SCORE + 1);
        boolean blacklisted = random.nextDouble() < blacklistProbability;
        return new RiskScore(name, score, blacklisted);
    }
}
