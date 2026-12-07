package ua.kpi.comsys.streams;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Stream;

public class SecurityLogAnalyzer {

    private static final String CRITICAL = "CRITICAL";

    public Optional<SecurityLog> findFirstCriticalEvent(Stream<SecurityLog> stream) {
        requireNonNull(stream, "stream");

        return stream
                .filter(Objects::nonNull)
                .filter(log -> CRITICAL.equalsIgnoreCase(log.severityLevel()))
                .findFirst();
    }

    public List<SecurityLog> getLogsBeforeDeadline(Stream<SecurityLog> stream, LocalDateTime deadline) {
        requireNonNull(stream, "stream");
        requireNonNull(deadline, "deadline");

        return stream
                .takeWhile(log -> log != null && Optional.ofNullable(log.timestamp())
                        .map(timestamp -> timestamp.isBefore(deadline))
                        .orElse(false))
                .toList();
    }

    public List<String> detectIpBursts(Stream<SecurityLog> stream, int burstThreshold, int maxIpsToReport) {
        requireNonNull(stream, "stream");

        return stream
                .gather(new IpBurstGatherer(burstThreshold, maxIpsToReport))
                .limit(maxIpsToReport)
                .toList();
    }

    private static void requireNonNull(Object value, String name) {
        if (value == null) {
            throw new IllegalArgumentException(name + " cannot be null");
        }
    }
}
