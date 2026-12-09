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
}
