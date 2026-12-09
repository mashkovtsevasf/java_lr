package ua.kpi.comsys.collections;

import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

public class LogAnalyzer {

    private static final String OCTET = "(?:25[0-5]|2[0-4]\\d|1\\d\\d|[1-9]?\\d)";
    private static final String IPV4 = OCTET + "(?:\\." + OCTET + "){3}";

    // Common Log Format: host ident authuser [date] "request" status bytes
    private static final Pattern LOG_LINE = Pattern.compile(
            "^(" + IPV4 + ") \\S+ \\S+ "
                    + "\\[\\d{2}/[A-Za-z]{3}/\\d{4}:\\d{2}:\\d{2}:\\d{2} [+-]\\d{4}\\] "
                    + "\"[^\"]+\" \\d{3} (?:\\d+|-)$");

    public Set<String> getUniqueIps(List<String> logLines) {
        requireLines(logLines);
        Set<String> ips = new LinkedHashSet<>();
        for (String line : logLines) {
            String ip = extractIp(line);
            if (ip != null) {
                ips.add(ip);
            }
        }
        return ips;
    }

    public List<String> getTopIps(List<String> logLines, int topN) {
        requireLines(logLines);
        if (topN <= 0) {
            throw new IllegalArgumentException("topN must be greater than 0");
        }
        Map<String, Integer> counts = new HashMap<>();
        for (String line : logLines) {
            String ip = extractIp(line);
            if (ip != null) {
                counts.merge(ip, 1, Integer::sum);
            }
        }
        // frequency descending, ties broken alphabetically
        return counts.entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue(Comparator.reverseOrder())
                        .thenComparing(Map.Entry.comparingByKey()))
                .limit(topN)
                .map(Map.Entry::getKey)
                .collect(Collectors.toList());
    }

    private static void requireLines(List<String> logLines) {
        if (logLines == null) {
            throw new IllegalArgumentException("logLines cannot be null");
        }
    }

    private static String extractIp(String line) {
        if (line == null) {
            return null;
        }
        Matcher matcher = LOG_LINE.matcher(line);
        return matcher.matches() ? matcher.group(1) : null;
    }
}
