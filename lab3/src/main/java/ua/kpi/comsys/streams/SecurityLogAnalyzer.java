package ua.kpi.comsys.streams;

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

    private static void requireNonNull(Object value, String name) {
        if (value == null) {
            throw new IllegalArgumentException(name + " cannot be null");
        }
    }
}
