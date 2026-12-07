package ua.kpi.comsys.vthreads;

@FunctionalInterface
public interface CreditAgency {

    RiskScore assess(CreditRequest request);
}
