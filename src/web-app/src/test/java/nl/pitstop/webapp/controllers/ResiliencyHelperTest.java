package nl.pitstop.webapp.controllers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;
import org.slf4j.Logger;
import org.springframework.web.servlet.ModelAndView;

class ResiliencyHelperTest {

    private final Logger logger = mock(Logger.class);
    private final ResiliencyHelper helper = new ResiliencyHelper(logger);
    private final ModelAndView fallback = new ModelAndView("offline");

    @Test
    void executeResilient_ActionSucceeds_ReturnsItsResultWithoutRetry() {
        AtomicInteger attempts = new AtomicInteger();
        ModelAndView result = new ModelAndView("index");

        ModelAndView actual = helper.executeResilient(() -> {
            attempts.incrementAndGet();
            return result;
        }, fallback);

        assertThat(actual).isSameAs(result);
        assertThat(attempts).hasValue(1);
        verify(logger, never()).warn(anyString(), any(Object.class));
    }

    @Test
    void executeResilient_ActionAlwaysFails_TriesSixTimesThenReturnsFallback() {
        // The first attempt + 5 retries.
        AtomicInteger attempts = new AtomicInteger();
        IllegalStateException failure = new IllegalStateException("API down");

        ModelAndView actual = helper.executeResilient(() -> {
            attempts.incrementAndGet();
            throw failure;
        }, fallback);

        assertThat(actual).isSameAs(fallback);
        assertThat(attempts).hasValue(1 + ResiliencyHelper.RETRIES).hasValue(6);
        // A warning for every failed attempt, then one error with the exception.
        verify(logger, times(6)).warn("Error occured during request-execution. Polly will retry. Exception: {}",
                "API down");
        verify(logger).error(eq("Error occured during request-execution. Polly will fallback. Exception: {}"),
                eq(failure), eq(failure));
    }

    @Test
    void executeResilient_ActionFailsFiveTimesThenSucceeds_ReturnsTheResult() {
        AtomicInteger attempts = new AtomicInteger();
        ModelAndView result = new ModelAndView("index");

        ModelAndView actual = helper.executeResilient(() -> {
            if (attempts.incrementAndGet() <= 5) {
                throw new IllegalStateException("not yet");
            }
            return result;
        }, fallback);

        assertThat(actual).isSameAs(result);
        assertThat(attempts).hasValue(6);
        verify(logger, never()).error(anyString(), any(Object.class), any(Object.class));
    }

    @Test
    void executeResilient_RetriesImmediately() {
        // No delay; RetryTemplate's default would wait 1 second between attempts.
        long start = System.nanoTime();

        helper.executeResilient(() -> {
            throw new IllegalStateException("API down");
        }, fallback);

        assertThat(System.nanoTime() - start).isLessThan(1_000_000_000L);
    }
}
