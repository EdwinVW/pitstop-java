package nl.pitstop.timeservice;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Settings of the {@link TimeWorker}. They are configurable so tests and manual checks don't have to wait a
 * day. The defaults live in {@code application.yml}.
 *
 * <p>Bound from {@code pitstop.time.*}. Values use Spring's duration format ({@code 10s}, {@code 1m},
 * {@code 1d}, or ISO-8601 such as {@code PT10S}). Override them with the environment variables
 * {@code PITSTOP_TIME_CHECKINTERVAL} and {@code PITSTOP_TIME_DAYLENGTH} (relaxed binding).
 *
 * @param checkInterval time between two checks; default {@code 10s}
 * @param dayLength     time that must have passed since the last publish (or the start) before the next
 *                      {@code DayHasPassed}; default {@code 1d}
 */
@ConfigurationProperties("pitstop.time")
public record TimeWorkerConfig(Duration checkInterval, Duration dayLength) {

    public TimeWorkerConfig {
        requirePositive(checkInterval, "pitstop.time.check-interval");
        requirePositive(dayLength, "pitstop.time.day-length");
    }

    private static void requirePositive(Duration value, String propertyName) {
        if (value == null || value.isZero() || value.isNegative()) {
            throw new IllegalArgumentException(
                    "Setting '" + propertyName + "' must be a positive duration (e.g. 10s or 1d), but is " + value);
        }
    }
}
