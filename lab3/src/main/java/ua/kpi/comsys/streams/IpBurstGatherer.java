package ua.kpi.comsys.streams;

import java.util.HashSet;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Gatherer;

public final class IpBurstGatherer implements Gatherer<SecurityLog, IpBurstGatherer.State, String> {

    private final int burstThreshold;
    private final int maxIpsToReport;

    public IpBurstGatherer(int burstThreshold, int maxIpsToReport) {
        if (burstThreshold <= 0) {
            throw new IllegalArgumentException("burstThreshold must be greater than 0");
        }
        if (maxIpsToReport <= 0) {
            throw new IllegalArgumentException("maxIpsToReport must be greater than 0");
        }
        this.burstThreshold = burstThreshold;
        this.maxIpsToReport = maxIpsToReport;
    }

    @Override
    public Supplier<State> initializer() {
        return State::new;
    }

    @Override
    public Integrator<State, SecurityLog, String> integrator() {
        return Integrator.of((state, log, downstream) -> {
            String ip = log == null ? null : log.ipAddress();
            if (ip == null) {
                state.currentIp = null;
                state.runLength = 0;
                return !downstream.isRejecting();
            }

            if (ip.equals(state.currentIp)) {
                state.runLength++;
            } else {
                state.currentIp = ip;
                state.runLength = 1;
            }

            if (state.runLength == burstThreshold && state.reported.add(ip)) {
                return downstream.push(ip) && state.reported.size() < maxIpsToReport;
            }
            return !downstream.isRejecting();
        });
    }

    public static final class State {

        private final Set<String> reported = new HashSet<>();
        private String currentIp;
        private int runLength;
    }
}
