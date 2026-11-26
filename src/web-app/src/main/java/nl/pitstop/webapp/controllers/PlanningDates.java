package nl.pitstop.webapp.controllers;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

import nl.pitstop.webapp.viewmodels.WorkshopManagementNewViewModel;

/**
 * Binding and formatting of the {@code planningDate} query parameter of the workshop pages.
 *
 * <p>The pages never get a 400 for this parameter: a missing or unreadable value becomes {@code null} or
 * 0001-01-01 (depending on the action), and the action runs anyway. Spring would answer 400 for a typed
 * parameter, so the controllers take the raw string and use these helpers.
 *
 * <p>Accepted are the ISO forms the pages generate ({@code yyyy-MM-dd}, optionally with an ISO time).
 */
final class PlanningDates {

    /** 0001-01-01 00:00: the value of a missing or unreadable date (see {@link #parseOrMinValue}). */
    static final LocalDateTime MIN_VALUE = WorkshopManagementNewViewModel.MIN_DATE_TIME;

    /** The format of the dates in URLs and API paths: {@code planningDate.ToString("yyyy-MM-dd")}. */
    private static final DateTimeFormatter ROUTE_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private PlanningDates() {
    }

    /** The parsed value, or {@code null} when missing or unreadable . */
    static LocalDateTime parseOrNull(String value) {
        if (value == null) {
            return null;
        }
        try {
            return LocalDate.parse(value).atStartOfDay();
        } catch (DateTimeParseException notADate) {
            try {
                return LocalDateTime.parse(value);
            } catch (DateTimeParseException notADateTime) {
                return null;
            }
        }
    }

    /** The parsed value, or 0001-01-01 when missing or unreadable. */
    static LocalDateTime parseOrMinValue(String value) {
        LocalDateTime date = parseOrNull(value);
        return date == null ? MIN_VALUE : date;
    }

    /** {@code date.ToString("yyyy-MM-dd")}. */
    static String format(LocalDateTime date) {
        return date.format(ROUTE_FORMAT);
    }
}
