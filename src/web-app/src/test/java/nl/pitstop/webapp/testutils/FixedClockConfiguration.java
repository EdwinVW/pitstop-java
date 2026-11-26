package nl.pitstop.webapp.testutils;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/** A fixed "today" for the controller tests: 2026-11-26. */
@TestConfiguration(proxyBeanMethods = false)
public class FixedClockConfiguration {

    public static final LocalDate TODAY = LocalDate.of(2026, 11, 26);

    @Bean
    @Primary
    Clock fixedClock() {
        ZoneId zone = ZoneId.systemDefault();
        return Clock.fixed(TODAY.atTime(10, 0).atZone(zone).toInstant(), zone);
    }
}
