package ua.kpi.comsys.collections;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class LogAnalyzerTest {

    private final LogAnalyzer analyzer = new LogAnalyzer();

    private static String line(String ip) {
        return ip + " - - [01/May/2025:07:20:10 +0000] \"GET / HTTP/1.1\" 200 512";
    }

    @Test
    void uniqueIpsFromSampleLine() {
        var lines = List.of("127.0.0.1 ident alice [01/May/2025:07:20:10 +0000] "
                + "\"GET /index.html HTTP/1.1\" 200 9481");
        assertEquals(Set.of("127.0.0.1"), analyzer.getUniqueIps(lines));
    }

    @Test
    void uniqueIpsRemovesDuplicates() {
        var lines = List.of(line("10.0.0.1"), line("10.0.0.2"), line("10.0.0.1"));
        assertEquals(Set.of("10.0.0.1", "10.0.0.2"), analyzer.getUniqueIps(lines));
    }

    @Test
    void uniqueIpsOfEmptyList() {
        assertTrue(analyzer.getUniqueIps(List.of()).isEmpty());
    }

    @Test
    void uniqueIpsAcceptsDashAsByteCount() {
        var lines = List.of("10.0.0.1 - - [01/May/2025:07:20:10 +0000] \"GET / HTTP/1.1\" 304 -");
        assertEquals(Set.of("10.0.0.1"), analyzer.getUniqueIps(lines));
    }

    @Test
    void uniqueIpsIgnoresInvalidLines() {
        var lines = Arrays.asList(
                "garbage",
                "",
                "   ",
                null,
                "256.1.1.1 - - [01/May/2025:07:20:10 +0000] \"GET / HTTP/1.1\" 200 512",
                "10.0.0.5 - - 01/May/2025:07:20:10 +0000 \"GET / HTTP/1.1\" 200 512",
                "10.0.0.6 - - [01/May/2025:07:20:10 +0000] GET / HTTP/1.1 200 512",
                "10.0.0.7 - - [01/May/2025:07:20:10 +0000] \"GET / HTTP/1.1\" 200",
                line("10.0.0.1"));
        assertEquals(Set.of("10.0.0.1"), analyzer.getUniqueIps(lines));
    }

    @Test
    void uniqueIpsNullThrows() {
        var ex = assertThrows(IllegalArgumentException.class, () -> analyzer.getUniqueIps(null));
        assertEquals("logLines cannot be null", ex.getMessage());
    }

    @Test
    void topIpsSortedByFrequencyDescending() {
        var lines = List.of(
                line("10.0.0.1"),
                line("10.0.0.2"), line("10.0.0.2"), line("10.0.0.2"),
                line("10.0.0.3"), line("10.0.0.3"));
        assertEquals(List.of("10.0.0.2", "10.0.0.3", "10.0.0.1"), analyzer.getTopIps(lines, 3));
    }

    @Test
    void topIpsBreaksTiesAlphabetically() {
        var lines = List.of(line("10.0.0.2"), line("10.0.0.10"), line("10.0.0.1"));
        assertEquals(List.of("10.0.0.1", "10.0.0.10", "10.0.0.2"), analyzer.getTopIps(lines, 3));
    }

    @Test
    void topIpsLimitsResultToTopN() {
        var lines = List.of(line("10.0.0.1"), line("10.0.0.1"), line("10.0.0.2"), line("10.0.0.3"));
        assertEquals(List.of("10.0.0.1", "10.0.0.2"), analyzer.getTopIps(lines, 2));
    }

    @Test
    void topIpsReturnsAllWhenFewerThanTopN() {
        var lines = List.of(line("10.0.0.2"), line("10.0.0.1"), line("10.0.0.1"));
        assertEquals(List.of("10.0.0.1", "10.0.0.2"), analyzer.getTopIps(lines, 10));
    }

    @Test
    void topIpsIgnoresInvalidLines() {
        var lines = Arrays.asList("garbage", null, line("10.0.0.1"), "300.0.0.1 - - bad");
        assertEquals(List.of("10.0.0.1"), analyzer.getTopIps(lines, 5));
    }

    @Test
    void topIpsOfEmptyList() {
        assertTrue(analyzer.getTopIps(List.of(), 3).isEmpty());
    }

    @Test
    void topIpsNullThrows() {
        var ex = assertThrows(IllegalArgumentException.class, () -> analyzer.getTopIps(null, 3));
        assertEquals("logLines cannot be null", ex.getMessage());
    }

    @Test
    void topIpsRejectsZeroTopN() {
        var ex = assertThrows(IllegalArgumentException.class,
                () -> analyzer.getTopIps(List.of(), 0));
        assertEquals("topN must be greater than 0", ex.getMessage());
    }

    @Test
    void topIpsRejectsNegativeTopN() {
        var ex = assertThrows(IllegalArgumentException.class,
                () -> analyzer.getTopIps(List.of(), -1));
        assertEquals("topN must be greater than 0", ex.getMessage());
    }

    @Test
    void topIpsChecksLogLinesBeforeTopN() {
        var ex = assertThrows(IllegalArgumentException.class, () -> analyzer.getTopIps(null, 0));
        assertEquals("logLines cannot be null", ex.getMessage());
    }
}
