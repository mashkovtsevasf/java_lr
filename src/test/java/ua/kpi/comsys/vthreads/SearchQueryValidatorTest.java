package ua.kpi.comsys.vthreads;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class SearchQueryValidatorTest {

    private static SearchQuery query(String origin, String destination, LocalDate date) {
        return new SearchQuery(origin, destination, date);
    }

    private static void assertRejected(SearchQuery query) {
        assertThrows(IllegalArgumentException.class, () -> SearchQueryValidator.validate(query));
    }

    @Test
    void acceptsValidQuery() {
        var query = query("KBP", "LHR", LocalDate.now().plusDays(30));
        assertDoesNotThrow(() -> SearchQueryValidator.validate(query));
    }

    @Test
    void acceptsTodayAndOneYearAhead() {
        assertDoesNotThrow(() -> SearchQueryValidator.validate(
                query("KBP", "LHR", LocalDate.now())));
        assertDoesNotThrow(() -> SearchQueryValidator.validate(
                query("KBP", "LHR", LocalDate.now().plusYears(1))));
    }

    @Test
    void rejectsNullQuery() {
        assertRejected(null);
    }

    @Test
    void rejectsPastDate() {
        assertRejected(query("KBP", "LHR", LocalDate.now().minusDays(1)));
    }

    @Test
    void rejectsDateBeyondOneYear() {
        assertRejected(query("KBP", "LHR", LocalDate.now().plusYears(1).plusDays(1)));
    }

    @Test
    void rejectsNullDate() {
        assertRejected(query("KBP", "LHR", null));
    }

    @Test
    void rejectsNullAirports() {
        var date = LocalDate.now().plusDays(5);
        assertRejected(query(null, "LHR", date));
        assertRejected(query("KBP", null, date));
    }

    @Test
    void rejectsMalformedOrigin() {
        var date = LocalDate.now().plusDays(5);
        assertRejected(query("kbp", "LHR", date));
        assertRejected(query("KB", "LHR", date));
        assertRejected(query("KBPX", "LHR", date));
        assertRejected(query("K1P", "LHR", date));
        assertRejected(query("", "LHR", date));
    }

    @Test
    void rejectsMalformedDestination() {
        var date = LocalDate.now().plusDays(5);
        assertRejected(query("KBP", "lhr", date));
        assertRejected(query("KBP", "LH", date));
        assertRejected(query("KBP", "LHRX", date));
    }

    @Test
    void rejectsSameOriginAndDestination() {
        assertRejected(query("KBP", "KBP", LocalDate.now().plusDays(5)));
    }
}
