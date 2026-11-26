package nl.pitstop.webapp.controllers;

import java.time.Duration;
import java.util.function.Supplier;

import org.slf4j.Logger;
import org.springframework.core.retry.RetryException;
import org.springframework.core.retry.RetryPolicy;
import org.springframework.core.retry.RetryTemplate;
import org.springframework.web.servlet.ModelAndView;

/**
 * Runs a controller action with retries and a fallback result, built on Spring Framework 7's core
 * {@link RetryTemplate}.
 *
 * <p>Behavior:
 * <ul>
 *   <li>Every exception is retried, 5 times, without delay: at most 6 executions of the action.</li>
 *   <li>Every failed execution is logged as a warning, including the last one.</li>
 *   <li>When the last execution fails too, the error is logged with the exception (incl. stack trace) and the
 *       fallback result (the area's Offline view) is returned.</li>
 * </ul>
 * The whole action is retried, so a failing POST is sent up to 6 times, also when the API did process it
 * (e.g. a 500 after a duplicate customer id; known issue).
 *
 * <p>Each controller creates its own helper with its own logger, so the log lines carry the
 * controller's name.
 */
public class ResiliencyHelper {

    /** 5 retries after the first attempt. */
    static final int RETRIES = 5;

    private final Logger logger;
    private final RetryTemplate retryTemplate;

    public ResiliencyHelper(Logger logger) {
        this.logger = logger;
        this.retryTemplate = new RetryTemplate(RetryPolicy.builder()
                .maxRetries(RETRIES)
                .delay(Duration.ZERO)   // retry immediately
                .build());
    }

    /**
     * Runs {@code action}; on an exception, retries it (5 times); when all attempts fail, returns
     * {@code fallbackResult}.
     */
    public ModelAndView executeResilient(Supplier<ModelAndView> action, ModelAndView fallbackResult) {
        try {
            return retryTemplate.execute(() -> {
                try {
                    return action.get();
                } catch (RuntimeException ex) {
                    // Logged here instead of in a RetryListener, so it runs for every failed attempt, the last one
                    // included.
                    logger.warn("Error occured during request-execution. Polly will retry. Exception: {}",
                            ex.getMessage());
                    throw ex;
                }
            });
        } catch (RetryException ex) {
            Throwable lastException = ex.getLastException();
            logger.error("Error occured during request-execution. Polly will fallback. Exception: {}",
                    lastException, lastException);
            return fallbackResult;
        }
    }
}
