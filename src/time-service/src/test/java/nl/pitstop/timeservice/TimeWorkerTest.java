package nl.pitstop.timeservice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.after;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.Duration;
import java.time.Instant;

import nl.pitstop.infrastructure.messaging.MessagePublisher;
import nl.pitstop.timeservice.events.DayHasPassed;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

/**
 * Tests of the TimeWorker. The day logic is driven through
 * {@link TimeWorker#checkDayHasPassed()} with a {@link MutableClock}, so no test waits for a day; the
 * lifecycle tests use the real scheduler with a very short check interval.
 */
class TimeWorkerTest {

    private static final Duration DAY = Duration.ofDays(1);
    private static final Duration CHECK_INTERVAL = Duration.ofSeconds(10);

    private MessagePublisher messagePublisher;
    private MutableClock clock;
    private TimeWorker worker;

    @BeforeEach
    void setUp() {
        messagePublisher = mock(MessagePublisher.class);
        clock = new MutableClock(Instant.parse("2026-11-26T10:15:30Z"));
        worker = new TimeWorker(messagePublisher, clock, new TimeWorkerConfig(CHECK_INTERVAL, DAY));
    }

    @AfterEach
    void tearDown() {
        worker.stop();
    }

    // --- the day logic (one check = one call of checkDayHasPassed) ---

    @Test
    void checkDayHasPassed_RightAfterStart_DoesNotPublish() {
        worker.checkDayHasPassed();

        verifyNoInteractions(messagePublisher);
    }

    @Test
    void checkDayHasPassed_JustBeforeADayHasPassed_DoesNotPublish() {
        clock.advance(DAY.minusNanos(1));

        worker.checkDayHasPassed();

        verifyNoInteractions(messagePublisher);
    }

    @Test
    void checkDayHasPassed_ExactlyADayAfterStart_PublishesOneDayHasPassed() {
        clock.advance(DAY);

        worker.checkDayHasPassed();

        ArgumentCaptor<Object> message = ArgumentCaptor.forClass(Object.class);
        verify(messagePublisher, times(1)).publishMessage(eq("DayHasPassed"), message.capture(), eq(""));
        assertThat(message.getValue()).isInstanceOfSatisfying(DayHasPassed.class, event -> {
            assertThat(event.messageType()).isEqualTo("DayHasPassed");
            assertThat(event.messageId()).isNotNull();
        });
    }

    @Test
    void checkDayHasPassed_NextChecksOnTheSameDay_DoNotPublishAgain() {
        clock.advance(DAY);
        worker.checkDayHasPassed();
        reset(messagePublisher);

        for (int check = 0; check < 100; check++) {
            clock.advance(CHECK_INTERVAL);
            worker.checkDayHasPassed();
        }

        verifyNoInteractions(messagePublisher);
    }

    @Test
    void checkDayHasPassed_ADayAfterThePreviousPublish_PublishesTheNextOne() {
        // Known issue (Q3): the previous publish happened 5 s after the first day had passed (the next
        // check), so the next day counts from that check, not from the start: it drifts by those 5 s.
        clock.advance(DAY.plusSeconds(5));
        worker.checkDayHasPassed();
        reset(messagePublisher);

        clock.advance(DAY.minusNanos(1));
        worker.checkDayHasPassed();
        verifyNoInteractions(messagePublisher);

        clock.advance(Duration.ofNanos(1));
        worker.checkDayHasPassed();
        verify(messagePublisher, times(1)).publishMessage(eq("DayHasPassed"), any(DayHasPassed.class), eq(""));
    }

    @Test
    void checkDayHasPassed_ChecksEveryIntervalForThreeDays_PublishesOncePerDayWithANewMessageId() {
        int checksInThreeDays = (int) (Duration.ofDays(3).toSeconds() / CHECK_INTERVAL.toSeconds());

        for (int check = 0; check < checksInThreeDays; check++) {
            clock.advance(CHECK_INTERVAL);
            worker.checkDayHasPassed();
        }

        ArgumentCaptor<DayHasPassed> events = ArgumentCaptor.forClass(DayHasPassed.class);
        verify(messagePublisher, times(3)).publishMessage(eq("DayHasPassed"), events.capture(), eq(""));
        assertThat(events.getAllValues()).extracting(DayHasPassed::messageId).doesNotHaveDuplicates();
    }

    @Test
    void checkDayHasPassed_ConfiguredDayLength_IsUsedInsteadOfADay() {
        TimeWorker shortDayWorker = new TimeWorker(messagePublisher, clock,
                new TimeWorkerConfig(Duration.ofSeconds(2), Duration.ofSeconds(30)));

        clock.advance(Duration.ofSeconds(29));
        shortDayWorker.checkDayHasPassed();
        verifyNoInteractions(messagePublisher);

        clock.advance(Duration.ofSeconds(1));
        shortDayWorker.checkDayHasPassed();
        verify(messagePublisher, times(1)).publishMessage(eq("DayHasPassed"), any(DayHasPassed.class), eq(""));
    }

    @Test
    void checkDayHasPassed_PublishFails_LogsAndKeepsCheckingAndThatDayIsLost() {
        doThrow(new UncheckedIOException(new IOException("connection lost")))
                .when(messagePublisher).publishMessage(anyString(), any(), anyString());
        clock.advance(DAY);

        // Must not throw: an exception would make the ScheduledExecutorService cancel all later checks.
        assertThatCode(worker::checkDayHasPassed).doesNotThrowAnyException();

        // The count restarted before the publish, so the failed day is not retried ...
        reset(messagePublisher);
        clock.advance(CHECK_INTERVAL);
        worker.checkDayHasPassed();
        verifyNoInteractions(messagePublisher);

        // ... and the next DayHasPassed follows a day after the failed one.
        clock.advance(DAY.minus(CHECK_INTERVAL));
        worker.checkDayHasPassed();
        verify(messagePublisher, times(1)).publishMessage(eq("DayHasPassed"), any(DayHasPassed.class), eq(""));
    }

    // --- the lifecycle (real scheduler, short interval) ---

    @Test
    void start_DayHasPassed_PublishesFromTheSchedulerAndIsRunning() {
        TimeWorker fastWorker = fastWorker();
        try {
            clock.advance(DAY);

            fastWorker.start();

            assertThat(fastWorker.isRunning()).isTrue();
            verify(messagePublisher, timeout(2000).times(1))
                    .publishMessage(eq("DayHasPassed"), any(DayHasPassed.class), eq(""));
        } finally {
            fastWorker.stop();
        }
    }

    @Test
    void stop_AfterStart_EndsTheChecks() {
        TimeWorker fastWorker = fastWorker();
        fastWorker.start();

        fastWorker.stop();
        clock.advance(Duration.ofDays(10));

        assertThat(fastWorker.isRunning()).isFalse();
        // stop() really ends the checks: no publish after it.
        verify(messagePublisher, after(300).never()).publishMessage(anyString(), any(), anyString());
    }

    @Test
    void start_AfterStop_ResumesTheChecksWithoutResettingTheDay() {
        TimeWorker fastWorker = fastWorker();
        try {
            fastWorker.start();
            fastWorker.stop();
            clock.advance(DAY);

            fastWorker.start();

            assertThat(fastWorker.isRunning()).isTrue();
            verify(messagePublisher, timeout(2000).times(1))
                    .publishMessage(eq("DayHasPassed"), any(DayHasPassed.class), eq(""));
        } finally {
            fastWorker.stop();
        }
    }

    @Test
    void start_CalledTwice_UsesOneScheduler() {
        TimeWorker fastWorker = fastWorker();
        try {
            fastWorker.start();
            fastWorker.start();
            clock.advance(DAY);

            // Two schedulers could both see the passed day before either one moved lastCheck on.
            verify(messagePublisher, after(300).times(1))
                    .publishMessage(eq("DayHasPassed"), any(DayHasPassed.class), eq(""));
        } finally {
            fastWorker.stop();
        }
    }

    @Test
    void stop_NeverStarted_DoesNothing() {
        assertThatCode(worker::stop).doesNotThrowAnyException();
        assertThat(worker.isRunning()).isFalse();
    }

    private TimeWorker fastWorker() {
        return new TimeWorker(messagePublisher, clock, new TimeWorkerConfig(Duration.ofMillis(10), DAY));
    }
}
