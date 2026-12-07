package ua.kpi.comsys.dop;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class NotificationProcessorTest {

    private NotificationProcessor processor;

    @BeforeEach
    void setUp() {
        processor = new NotificationProcessor();
    }

    @Test
    void processesTextMessage() {
        String expected = """
                Notification: TEXT
                From: alice
                Message: Hello, world!
                """;

        assertEquals(expected, processor.process(new TextMsg("alice", "Hello, world!")));
    }

    @Test
    void processesImageMessage() {
        String expected = """
                Notification: IMAGE
                From: bob
                URL: https://cdn.example.com/cat.png (512 KB)
                """;

        assertEquals(expected, processor.process(new ImageMsg("bob", "https://cdn.example.com/cat.png", 512)));
    }

    @Test
    void processesAudioMessage() {
        String expected = """
                Notification: AUDIO
                From: carol
                Duration: 75 seconds
                """;

        assertEquals(expected, processor.process(new AudioMsg("carol", 75)));
    }

    @Test
    void throwsOnNullNotification() {
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () -> processor.process(null));

        assertEquals("Notification cannot be null", ex.getMessage());
    }

    @Test
    void keepsSpecialCharactersOfPayloadAsIs() {
        String expected = """
                Notification: TEXT
                From: dave
                Message: 100% done, see %s and "quotes"
                """;

        assertEquals(expected, processor.process(new TextMsg("dave", "100% done, see %s and \"quotes\"")));
    }

    @ParameterizedTest
    @MethodSource("headers")
    void firstLineMatchesNotificationType(Notification notification, String header) {
        String firstLine = processor.process(notification).lines().findFirst().orElseThrow();

        assertEquals(header, firstLine);
    }

    @ParameterizedTest
    @MethodSource("headers")
    void secondLineContainsSender(Notification notification) {
        String secondLine = processor.process(notification).lines().skip(1).findFirst().orElseThrow();

        assertEquals("From: " + notification.sender(), secondLine);
    }

    @ParameterizedTest
    @MethodSource("headers")
    void everyReportHasExactlyThreeLines(Notification notification) {
        assertEquals(3, processor.process(notification).lines().count());
    }

    static Stream<Arguments> headers() {
        return Stream.of(
                Arguments.of(new TextMsg("u1", "hi"), "Notification: TEXT"),
                Arguments.of(new ImageMsg("u2", "a.jpg", 1), "Notification: IMAGE"),
                Arguments.of(new AudioMsg("u3", 1), "Notification: AUDIO"));
    }
}
