package nl.pitstop.timeservice;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

import nl.pitstop.infrastructure.messaging.MessagePublisher;
import nl.pitstop.timeservice.events.DayHasPassed;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.SmartLifecycle;
import org.springframework.stereotype.Component;

/**
 * Publishes {@code DayHasPassed} once a day has passed since the service started, and from then on once a
 * day has passed since the previous publish.
 *
 * <p>A {@link SmartLifecycle} bean that checks the clock every check interval: Spring calls {@link #start()} after all beans are created, and {@link #stop()} on
 * shutdown, before the {@link MessagePublisher} is closed.
 *
 * <p>Known issue (Q3): the day is counted from the moment the worker was created, not from midnight,
 * and every publish restarts the count at the time of that check, so each day drifts by up to one check
 * interval. A restart resets the count.
 */
@Component
public class TimeWorker implements SmartLifecycle {

    private static final Logger log = LoggerFactory.getLogger(TimeWorker.class);

    /** How long {@link #stop()} waits for a check that is still running (e.g. a publish) to finish. */
    private static final Duration STOP_TIMEOUT = Duration.ofSeconds(5);

    private final MessagePublisher messagePublisher;
    private final Clock clock;
    private final Duration checkInterval;
    private final Duration dayLength;

    // Only read and written by checkDayHasPassed(), which runs on the single scheduler thread (the
    // constructor's write is visible to it: submitting a task to an executor is a happens-before edge).
    private LocalDateTime lastCheck;

    // start() and stop() are synchronized, so a scheduler is never created twice or leaked.
    private ScheduledExecutorService scheduler;
    private volatile boolean running;

    public TimeWorker(MessagePublisher messagePublisher, Clock clock, TimeWorkerConfig config) {
        this.messagePublisher = messagePublisher;
        this.clock = clock;
        this.checkInterval = config.checkInterval();
        this.dayLength = config.dayLength();
        // The count starts when the worker is created (after the publisher has connected).
        this.lastCheck = LocalDateTime.now(clock);
    }

    /**
     * Start the checks: the first one immediately, then one every check interval.
     *
     * <p>A single-thread {@link ScheduledExecutorService} runs the checks, so {@link #stop()} really ends
     * them. Why this mechanism:
     * <ul>
     *   <li>{@code scheduleWithFixedDelay} waits the interval <em>after</em> each check, so a slow
     *       check (e.g. a publish that retries) never overlaps the next one;</li>
     *   <li>one thread runs the checks one at a time, so {@code lastCheck} needs no locking;</li>
     *   <li>the worker owns the executor, so it can stop it in {@link #stop()} and create a new one when
     *       Spring restarts the lifecycle. Spring's {@code @Scheduled} cannot be stopped per bean, and a
     *       {@code TaskScheduler} bean would only add a dependency on Spring's scheduling setup for what
     *       the JDK already offers;</li>
     *   <li>no hand-written sleep loop with interrupt handling.</li>
     * </ul>
     * The thread is a daemon thread; {@code spring.main.keep-alive} keeps the JVM alive, so a context that
     * fails to stop cleanly can never hang the process on this thread.
     */
    @Override
    public synchronized void start() {
        if (running) {
            return;
        }
        scheduler = Executors.newSingleThreadScheduledExecutor(
                Thread.ofPlatform().name("time-worker").daemon(true).factory());
        scheduler.scheduleWithFixedDelay(
                this::checkDayHasPassed, 0, checkInterval.toNanos(), TimeUnit.NANOSECONDS);
        running = true;
    }

    /**
     * Stop the checks. A check that is running (e.g. publishing) may finish first; no new check starts.
     * {@code shutdown()} cancels the periodic task (the default policy of {@code ScheduledThreadPoolExecutor}),
     * so no further check runs once this method returns.
     */
    @Override
    public synchronized void stop() {
        if (scheduler != null) {
            scheduler.shutdown();
            try {
                if (!scheduler.awaitTermination(STOP_TIMEOUT.toMillis(), TimeUnit.MILLISECONDS)) {
                    scheduler.shutdownNow();
                }
            } catch (InterruptedException ex) {
                scheduler.shutdownNow();
                Thread.currentThread().interrupt();
            }
            scheduler = null;
        }
        running = false;
    }

    @Override
    public boolean isRunning() {
        return running;
    }

    /**
     * One check: publish {@code DayHasPassed} when a full day has passed since the last
     * publish (or since the start). Package-private so tests can drive it with their own clock, without
     * waiting for the scheduler.
     */
    void checkDayHasPassed() {
        LocalDateTime now = LocalDateTime.now(clock);
        // A day has passed as soon as at least the day length (24 hours by default) has elapsed. LocalDateTime
        // ignores time-zone offsets (a DST change makes that "day" an hour longer or shorter; containers run
        // in UTC, so there it does not occur).
        if (Duration.between(lastCheck, now).compareTo(dayLength) >= 0) {
            log.info("Day has passed!");
            lastCheck = now;
            // Known issue (Q20): the event carries no date (see DayHasPassed).
            DayHasPassed event = new DayHasPassed(UUID.randomUUID());
            try {
                messagePublisher.publishMessage(event.messageType(), event, "");
            } catch (RuntimeException ex) {
                // A failed publish (e.g. RabbitMQ unreachable) is logged and the checks go on: an uncaught
                // exception would make the ScheduledExecutorService cancel all further checks silently,
                // leaving a process that runs but never publishes again. lastCheck has already
                // moved on, so this day's DayHasPassed is lost; the next one follows a day later.
                log.error("Error publishing DayHasPassed.", ex);
            }
        }
    }
}
