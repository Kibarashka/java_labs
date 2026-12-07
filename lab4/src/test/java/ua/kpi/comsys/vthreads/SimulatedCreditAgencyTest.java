package ua.kpi.comsys.vthreads;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

class SimulatedCreditAgencyTest {

    private static final CreditRequest REQUEST = new CreditRequest("1234567890", new BigDecimal("5000"), 12);

    @Test
    @Timeout(2)
    void returnsScoreInRangeAfterBlockingDelay() {
        SimulatedCreditAgency agency = new SimulatedCreditAgency("TestBureau", 0.0);

        long start = System.nanoTime();
        RiskScore score = agency.assess(REQUEST);
        long elapsedMs = (System.nanoTime() - start) / 1_000_000;

        assertEquals("TestBureau", score.agencyName());
        assertTrue(score.score() >= 300 && score.score() <= 850);
        assertFalse(score.isBlacklisted());
        assertTrue(elapsedMs >= 300, "delay was " + elapsedMs + " ms");
    }

    @Test
    @Timeout(2)
    void alwaysBlacklistsWithProbabilityOne() {
        assertTrue(new SimulatedCreditAgency("Registry", 1.0).assess(REQUEST).isBlacklisted());
    }

    @Test
    void defaultAgenciesAreTheThreeBureaus() {
        List<String> names = SimulatedCreditAgency.defaultAgencies().stream()
                .map(agency -> ((SimulatedCreditAgency) agency).assess(REQUEST).agencyName())
                .toList();

        assertEquals(List.of("BureauCreditHistory", "BankInternalScoring", "BlacklistRegistry"), names);
    }

    @Test
    void rejectsInvalidConstructorArguments() {
        assertThrows(IllegalArgumentException.class, () -> new SimulatedCreditAgency(" ", 0.1));
        assertThrows(IllegalArgumentException.class, () -> new SimulatedCreditAgency(null, 0.1));
        assertThrows(IllegalArgumentException.class, () -> new SimulatedCreditAgency("A", -0.1));
        assertThrows(IllegalArgumentException.class, () -> new SimulatedCreditAgency("A", 1.1));
    }

    @Test
    void interruptionIsReportedAsAgencyFailure() {
        Thread.currentThread().interrupt();

        assertThrows(AgencyUnavailableException.class, () -> new SimulatedCreditAgency("A", 0.0).assess(REQUEST));
        assertTrue(Thread.interrupted());
    }
}
