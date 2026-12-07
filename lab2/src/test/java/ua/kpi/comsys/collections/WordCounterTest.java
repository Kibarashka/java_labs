package ua.kpi.comsys.collections;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class WordCounterTest {

    private WordCounter counter;

    @BeforeEach
    void setUp() {
        counter = new WordCounter();
    }

    @Nested
    class CountWords {

        @Test
        void throwsOnNullInput() {
            assertThrows(IllegalArgumentException.class, () -> counter.countWords(null));
        }

        @Test
        void returnsEmptyMapForEmptyList() {
            assertTrue(counter.countWords(List.of()).isEmpty());
        }

        @Test
        void countsWordsAcrossLines() {
            List<String> lines = List.of("the quick brown fox", "jumps over the lazy dog", "the end");

            Map<String, Integer> result = counter.countWords(lines);

            assertEquals(3, result.get("the"));
            assertEquals(1, result.get("fox"));
            assertEquals(1, result.get("end"));
            assertEquals(9, result.size());
        }

        @Test
        void isCaseInsensitive() {
            Map<String, Integer> result = counter.countWords(List.of("Java JAVA java JaVa"));

            assertEquals(Map.of("java", 4), result);
        }

        @Test
        void splitsOnPunctuationAndWhitespace() {
            Map<String, Integer> result = counter.countWords(List.of("Hello, world! Hello...world?\tHELLO"));

            assertEquals(Map.of("hello", 3, "world", 2), result);
        }

        @Test
        void keepsDigitsAsPartOfWords() {
            Map<String, Integer> result = counter.countWords(List.of("java25 is newer than java21, 2025 java25"));

            assertEquals(2, result.get("java25"));
            assertEquals(1, result.get("java21"));
            assertEquals(1, result.get("2025"));
        }

        @Test
        void treatsNonLatinCharactersAsSeparators() {
            Map<String, Integer> result = counter.countWords(List.of("café привіт naïve"));

            assertEquals(Map.of("caf", 1, "na", 1, "ve", 1), result);
        }

        @Test
        void ignoresEmptyTokensAndBlankLines() {
            Map<String, Integer> result = counter.countWords(List.of("", "   ", "---", "  word  ", ",,,"));

            assertEquals(Map.of("word", 1), result);
        }

        @Test
        void skipsNullLines() {
            Map<String, Integer> result = counter.countWords(Arrays.asList("one", null, "one two"));

            assertEquals(Map.of("one", 2, "two", 1), result);
        }

        @Test
        void doesNotModifyInputList() {
            List<String> lines = new ArrayList<>(List.of("a b", "c"));

            counter.countWords(lines);

            assertEquals(List.of("a b", "c"), lines);
        }
    }

    @Nested
    class GetUniqueWords {

        @Test
        void throwsOnNullInput() {
            assertThrows(IllegalArgumentException.class, () -> counter.getUniqueWords(null));
        }

        @Test
        void returnsEmptySetForEmptyList() {
            assertTrue(counter.getUniqueWords(List.of()).isEmpty());
        }

        @Test
        void returnsLowercaseUniqueWords() {
            Set<String> result = counter.getUniqueWords(List.of("To be, or not to BE", "That is the question"));

            assertEquals(Set.of("to", "be", "or", "not", "that", "is", "the", "question"), result);
        }

        @Test
        void ignoresPunctuationOnlyLines() {
            assertTrue(counter.getUniqueWords(List.of("!!!", "...", " ")).isEmpty());
        }

        @Test
        void skipsNullLines() {
            assertEquals(Set.of("alpha"), counter.getUniqueWords(Arrays.asList(null, "Alpha", null)));
        }

        @Test
        void matchesKeySetOfCountWords() {
            List<String> lines = List.of("One fish, two fish", "Red fish; blue FISH", "1 2 3 one");

            assertEquals(counter.countWords(lines).keySet(), counter.getUniqueWords(lines));
        }
    }
}
