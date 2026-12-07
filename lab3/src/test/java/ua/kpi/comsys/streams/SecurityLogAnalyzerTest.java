package ua.kpi.comsys.streams;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class SecurityLogAnalyzerTest {

    private static final LocalDateTime START = LocalDateTime.of(2026, 1, 1, 0, 0);

    private SecurityLogAnalyzer analyzer;

    @BeforeEach
    void setUp() {
        analyzer = new SecurityLogAnalyzer();
    }

    private static SecurityLog log(String ip, String severity, int minute) {
        return new SecurityLog(ip, severity, "event #" + minute, START.plusMinutes(minute));
    }

    private static Stream<SecurityLog> infiniteLogs(String severity) {
        AtomicInteger counter = new AtomicInteger();
        return Stream.generate(() -> {
            int n = counter.getAndIncrement();
            return log("10.0.0." + (n % 250), severity, n);
        });
    }

    @Nested
    class FindFirstCriticalEvent {

        @Test
        void throwsOnNullStream() {
            assertThrows(IllegalArgumentException.class, () -> analyzer.findFirstCriticalEvent(null));
        }

        @Test
        void returnsFirstCriticalFromFiniteStream() {
            Stream<SecurityLog> logs = Stream.of(
                    log("1.1.1.1", "INFO", 0),
                    log("2.2.2.2", "CRITICAL", 1),
                    log("3.3.3.3", "CRITICAL", 2));

            Optional<SecurityLog> result = analyzer.findFirstCriticalEvent(logs);

            assertEquals(Optional.of("2.2.2.2"), result.map(SecurityLog::ipAddress));
        }

        @Test
        void returnsEmptyWhenNoCriticalInFiniteStream() {
            Stream<SecurityLog> logs = Stream.of(log("1.1.1.1", "INFO", 0), log("1.1.1.1", "WARN", 1));

            assertTrue(analyzer.findFirstCriticalEvent(logs).isEmpty());
        }

        @Test
        void returnsEmptyForEmptyStream() {
            assertTrue(analyzer.findFirstCriticalEvent(Stream.empty()).isEmpty());
        }

        @Test
        void matchesSeverityIgnoringCase() {
            Optional<SecurityLog> result = analyzer.findFirstCriticalEvent(Stream.of(log("1.1.1.1", "critical", 0)));

            assertTrue(result.isPresent());
        }

        @Test
        @Timeout(2)
        void stopsOnInfiniteStream() {
            Stream<SecurityLog> logs = Stream.iterate(0, i -> i + 1)
                    .map(i -> log("10.0.0.1", i == 10_000 ? "CRITICAL" : "INFO", i));

            Optional<SecurityLog> result = analyzer.findFirstCriticalEvent(logs);

            assertEquals(Optional.of("event #10000"), result.map(SecurityLog::eventDescription));
        }
    }

    @Nested
    class GetLogsBeforeDeadline {

        @Test
        void throwsOnNullStream() {
            assertThrows(IllegalArgumentException.class, () -> analyzer.getLogsBeforeDeadline(null, START));
        }

        @Test
        void throwsOnNullDeadline() {
            assertThrows(IllegalArgumentException.class, () -> analyzer.getLogsBeforeDeadline(Stream.empty(), null));
        }

        @Test
        @Timeout(2)
        void collectsLogsUntilDeadlineFromInfiniteStream() {
            List<SecurityLog> result = analyzer.getLogsBeforeDeadline(infiniteLogs("INFO"), START.plusMinutes(5));

            assertEquals(5, result.size());
            assertEquals(START.plusMinutes(4), result.getLast().timestamp());
        }

        @Test
        @Timeout(2)
        void excludesLogExactlyAtDeadline() {
            List<SecurityLog> result = analyzer.getLogsBeforeDeadline(infiniteLogs("INFO"), START);

            assertTrue(result.isEmpty());
        }

        @Test
        void stopsAtFirstLogAfterDeadlineEvenIfLaterOnesAreEarlier() {
            Stream<SecurityLog> logs = Stream.of(log("a", "INFO", 0), log("b", "INFO", 10), log("c", "INFO", 1));

            List<SecurityLog> result = analyzer.getLogsBeforeDeadline(logs, START.plusMinutes(5));

            assertEquals(List.of("a"), result.stream().map(SecurityLog::ipAddress).toList());
        }

        @Test
        void returnsWholeFiniteStreamIfDeadlineNeverReached() {
            Stream<SecurityLog> logs = Stream.of(log("a", "INFO", 0), log("b", "INFO", 1));

            assertEquals(2, analyzer.getLogsBeforeDeadline(logs, START.plusDays(1)).size());
        }

        @Test
        void stopsOnLogWithoutTimestamp() {
            Stream<SecurityLog> logs = Stream.of(log("a", "INFO", 0), new SecurityLog("b", "INFO", "no time", null));

            assertEquals(1, analyzer.getLogsBeforeDeadline(logs, START.plusDays(1)).size());
        }
    }

    @Nested
    class DetectIpBursts {

        @Test
        void throwsOnNullStream() {
            assertThrows(IllegalArgumentException.class, () -> analyzer.detectIpBursts(null, 3, 1));
        }

        @ParameterizedTest
        @ValueSource(ints = {0, -1})
        void throwsOnNonPositiveThreshold(int threshold) {
            assertThrows(IllegalArgumentException.class, () -> analyzer.detectIpBursts(Stream.empty(), threshold, 1));
        }

        @ParameterizedTest
        @ValueSource(ints = {0, -5})
        void throwsOnNonPositiveMaxIps(int maxIps) {
            assertThrows(IllegalArgumentException.class, () -> analyzer.detectIpBursts(Stream.empty(), 3, maxIps));
        }

        @Test
        void detectsConsecutiveRunsOnly() {
            Stream<SecurityLog> logs = Stream.of("A", "A", "B", "A", "A", "A", "C", "C", "C", "C")
                    .map(ip -> log(ip, "WARN", 0));

            assertEquals(List.of("A", "C"), analyzer.detectIpBursts(logs, 3, 10));
        }

        @Test
        void reportsEachIpOnlyOnce() {
            Stream<SecurityLog> logs = Stream.of("A", "A", "B", "A", "A", "B", "B")
                    .map(ip -> log(ip, "WARN", 0));

            assertEquals(List.of("A", "B"), analyzer.detectIpBursts(logs, 2, 10));
        }

        @Test
        void thresholdOfOneReportsEveryNewIp() {
            Stream<SecurityLog> logs = Stream.of("A", "B", "A", "C").map(ip -> log(ip, "WARN", 0));

            assertEquals(List.of("A", "B", "C"), analyzer.detectIpBursts(logs, 1, 10));
        }

        @Test
        void nullEntriesBreakTheRun() {
            Stream<SecurityLog> logs = Stream.of(log("A", "WARN", 0), null, log("A", "WARN", 1));

            assertTrue(analyzer.detectIpBursts(logs, 2, 1).isEmpty());
        }

        @Test
        void returnsEmptyWhenNoBurstInFiniteStream() {
            Stream<SecurityLog> logs = Stream.of("A", "B", "A", "B").map(ip -> log(ip, "WARN", 0));

            assertTrue(analyzer.detectIpBursts(logs, 2, 5).isEmpty());
        }

        @Test
        @Timeout(2)
        void stopsAfterMaxIpsOnInfiniteStream() {
            AtomicInteger counter = new AtomicInteger();
            Stream<SecurityLog> logs = Stream.generate(() -> {
                int n = counter.getAndIncrement();
                return log("192.168.0." + (n / 4), "WARN", n);
            });

            assertEquals(List.of("192.168.0.0", "192.168.0.1", "192.168.0.2"), analyzer.detectIpBursts(logs, 4, 3));
        }

        @Test
        @Timeout(2)
        void consumesOnlyWhatIsNeeded() {
            AtomicInteger pulled = new AtomicInteger();
            Stream<SecurityLog> logs = Stream.generate(() -> log("attacker", "WARN", pulled.getAndIncrement()));

            assertEquals(List.of("attacker"), analyzer.detectIpBursts(logs, 5, 1));
            assertEquals(5, pulled.get());
        }
    }
}
