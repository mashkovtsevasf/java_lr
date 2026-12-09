package ua.kpi.comsys.vthreads;

import java.time.LocalDate;
import java.util.regex.Pattern;

final class SearchQueryValidator {

    private static final Pattern IATA_CODE = Pattern.compile("[A-Z]{3}");

    private SearchQueryValidator() {
    }

    static void validate(SearchQuery query) {
        if (query == null) {
            throw new IllegalArgumentException("query cannot be null");
        }
        requireIata(query.origin(), "origin");
        requireIata(query.destination(), "destination");
        if (query.origin().equals(query.destination())) {
            throw new IllegalArgumentException("destination must differ from origin");
        }
        LocalDate date = query.date();
        if (date == null) {
            throw new IllegalArgumentException("date cannot be null");
        }
        LocalDate today = LocalDate.now();
        if (date.isBefore(today) || date.isAfter(today.plusYears(1))) {
            throw new IllegalArgumentException("date must be within the next year");
        }
    }

    private static void requireIata(String code, String field) {
        if (code == null || !IATA_CODE.matcher(code).matches()) {
            throw new IllegalArgumentException(field + " must be a 3-letter uppercase IATA code");
        }
    }
}
