package ua.kpi.comsys.dop;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class NotificationValidationTest {

    @Nested
    @DisplayName("TextMsg")
    class TextMsgTest {

        @Test
        void createsValidRecord() {
            TextMsg msg = new TextMsg("alice", "Hello");

            assertAll(
                    () -> assertEquals("alice", msg.sender()),
                    () -> assertEquals("Hello", msg.text()));
        }

        @ParameterizedTest
        @NullAndEmptySource
        @ValueSource(strings = {" ", "\t", "\n  "})
        void rejectsInvalidSender(String sender) {
            assertThrows(IllegalArgumentException.class, () -> new TextMsg(sender, "Hello"));
        }

        @ParameterizedTest
        @NullAndEmptySource
        @ValueSource(strings = {" ", "\t", "\n  "})
        void rejectsInvalidText(String text) {
            assertThrows(IllegalArgumentException.class, () -> new TextMsg("alice", text));
        }
    }

    @Nested
    @DisplayName("ImageMsg")
    class ImageMsgTest {

        @Test
        void createsValidRecord() {
            ImageMsg msg = new ImageMsg("bob", "https://cdn.example.com/cat.png", 256);

            assertAll(
                    () -> assertEquals("bob", msg.sender()),
                    () -> assertEquals("https://cdn.example.com/cat.png", msg.url()),
                    () -> assertEquals(256, msg.sizeKb()));
        }

        @Test
        void acceptsMinimalPositiveSize() {
            assertDoesNotThrow(() -> new ImageMsg("bob", "img.png", 1));
        }

        @ParameterizedTest
        @NullAndEmptySource
        @ValueSource(strings = {" ", "\t"})
        void rejectsInvalidSender(String sender) {
            assertThrows(IllegalArgumentException.class, () -> new ImageMsg(sender, "img.png", 10));
        }

        @ParameterizedTest
        @NullAndEmptySource
        @ValueSource(strings = {" ", "\t"})
        void rejectsInvalidUrl(String url) {
            assertThrows(IllegalArgumentException.class, () -> new ImageMsg("bob", url, 10));
        }

        @ParameterizedTest
        @ValueSource(ints = {0, -1, Integer.MIN_VALUE})
        void rejectsNonPositiveSize(int sizeKb) {
            assertThrows(IllegalArgumentException.class, () -> new ImageMsg("bob", "img.png", sizeKb));
        }
    }

    @Nested
    @DisplayName("AudioMsg")
    class AudioMsgTest {

        @Test
        void createsValidRecord() {
            AudioMsg msg = new AudioMsg("carol", 90);

            assertAll(
                    () -> assertEquals("carol", msg.sender()),
                    () -> assertEquals(90, msg.durationSeconds()));
        }

        @Test
        void acceptsMinimalPositiveDuration() {
            assertDoesNotThrow(() -> new AudioMsg("carol", 1));
        }

        @ParameterizedTest
        @NullAndEmptySource
        @ValueSource(strings = {" ", "\t"})
        void rejectsInvalidSender(String sender) {
            assertThrows(IllegalArgumentException.class, () -> new AudioMsg(sender, 30));
        }

        @ParameterizedTest
        @ValueSource(ints = {0, -1, Integer.MIN_VALUE})
        void rejectsNonPositiveDuration(int duration) {
            assertThrows(IllegalArgumentException.class, () -> new AudioMsg("carol", duration));
        }
    }

    @Test
    void recordsAreValueObjects() {
        assertAll(
                () -> assertEquals(new TextMsg("a", "b"), new TextMsg("a", "b")),
                () -> assertEquals(new ImageMsg("a", "u", 1), new ImageMsg("a", "u", 1)),
                () -> assertEquals(new AudioMsg("a", 5), new AudioMsg("a", 5)));
    }
}
