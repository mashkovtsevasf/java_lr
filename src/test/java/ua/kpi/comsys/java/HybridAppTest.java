package ua.kpi.comsys.java;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

class HybridAppTest {

    @Test
    @Timeout(10)
    void mainPrintsExtensionAndConversionResults() {
        PrintStream original = System.out;
        var buffer = new ByteArrayOutputStream();
        System.setOut(new PrintStream(buffer, true, StandardCharsets.UTF_8));
        try {
            HybridApp.main(new String[0]);
        } finally {
            System.setOut(original);
        }
        String output = buffer.toString(StandardCharsets.UTF_8);
        assertTrue(output.contains("Extension Result: [PROVIDER: FX-RISK-25]"), output);
        assertTrue(output.contains("Processed result: [92.9200, 11435.826000, 1010.00]"), output);
        assertTrue(output.contains("VIP"), output);
    }
}
