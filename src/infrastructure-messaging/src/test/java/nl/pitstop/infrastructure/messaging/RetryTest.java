package nl.pitstop.infrastructure.messaging;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;

class RetryTest {

    @Test
    void returnsResultOfFirstSuccessfulAttempt() {
        AtomicInteger attempts = new AtomicInteger();

        String result = Retry.run(3, Duration.ZERO, "testing", () -> {
            if (attempts.incrementAndGet() < 3) {
                throw new IOException("not yet");
            }
            return "connected";
        });

        assertThat(result).isEqualTo("connected");
        assertThat(attempts).hasValue(3);
    }

    @Test
    void runsVoidActionOnceWhenItSucceeds() {
        AtomicInteger attempts = new AtomicInteger();

        Retry.run(9, Duration.ZERO, "testing", () -> {
            attempts.incrementAndGet();
        });

        assertThat(attempts).hasValue(1);
    }

    @Test
    void givesUpAfterOneAttemptPlusTheRetriesAndKeepsTheLastFailureAsCause() {
        AtomicInteger attempts = new AtomicInteger();

        assertThatThrownBy(() -> Retry.run(9, Duration.ZERO, "connecting to RabbitMQ", () -> {
            throw new IOException("failure " + attempts.incrementAndGet());
        }))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Error connecting to RabbitMQ. Giving up after 10 attempts.")
                .hasRootCauseMessage("failure 10");
        assertThat(attempts).hasValue(10);
    }
}
