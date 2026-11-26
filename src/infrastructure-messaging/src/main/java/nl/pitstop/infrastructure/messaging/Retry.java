package nl.pitstop.infrastructure.messaging;

import java.time.Duration;
import java.util.concurrent.Callable;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Small hand-written retry helper for startup actions, such as connecting to RabbitMQ or initializing
 * a database. Small enough that a resilience library does not pay off (see ADR-0003).
 *
 * <p>Semantics: one initial attempt plus at most {@code retries} retries, with a fixed delay in between,
 * so {@code run(9, 5s, ...)} tries at most 10 times.
 */
public final class Retry {

    private static final Logger log = LoggerFactory.getLogger(Retry.class);

    /** An action without a result that may throw a checked exception. */
    @FunctionalInterface
    public interface Action {
        void run() throws Exception;
    }

    private Retry() {
    }

    /**
     * Run an action, retrying it when it throws.
     *
     * @param retries     maximum number of retries after the first attempt
     * @param delay       wait time between attempts
     * @param description what the action does, used in the log, e.g. {@code "connecting to RabbitMQ"}
     * @param action      the action to run
     * @throws IllegalStateException when the last attempt fails (with that failure as the cause), or
     *                               when the thread is interrupted while waiting
     */
    public static void run(int retries, Duration delay, String description, Action action) {
        run(retries, delay, description, () -> {
            action.run();
            return null;
        });
    }

    /**
     * Run an action that produces a result, retrying it when it throws.
     *
     * @return the result of the first successful attempt
     * @see #run(int, Duration, String, Action)
     */
    public static <T> T run(int retries, Duration delay, String description, Callable<T> action) {
        int attempt = 0;
        while (true) {
            try {
                return action.call();
            } catch (Exception ex) {
                if (attempt >= retries) {
                    throw new IllegalStateException(
                            "Error " + description + ". Giving up after " + (attempt + 1) + " attempts.", ex);
                }
                attempt++;
                // E.g. "Error connecting to RabbitMQ. Retrying in 5 sec.", plus the cause, because a bare
                // "error" is hard to troubleshoot.
                log.error("Error {}. Retrying in {} sec. ({})", description, delay.toSeconds(), ex.toString());
                sleep(delay, description);
            }
        }
    }

    private static void sleep(Duration delay, String description) {
        try {
            Thread.sleep(delay);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while retrying: " + description, ex);
        }
    }
}
