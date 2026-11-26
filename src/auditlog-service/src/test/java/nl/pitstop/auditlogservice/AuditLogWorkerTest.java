package nl.pitstop.auditlogservice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import nl.pitstop.infrastructure.messaging.MessageHandler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AuditLogWorkerTest {

    private static final String NL = System.lineSeparator();
    private static final String BODY = "{\"messageId\":\"1d3e5f7a-2b4c-4d6e-8f0a-1b2c3d4e5f60\",\"messageType\":\"DayHasPassed\"}";

    @TempDir
    Path tempDir;

    private MessageHandler messageHandler;

    @BeforeEach
    void setUp() {
        messageHandler = mock(MessageHandler.class);
    }

    @Test
    void handleMessage_WritesTimestampedLineToDailyFile() throws IOException {
        // 9 fraction digits on purpose: the format keeps 6 and truncates.
        AuditLogWorker worker = createWorker(tempDir, fixedClock("2026-11-26T08:15:30.123456789Z"));

        worker.handleMessage("DayHasPassed", BODY);

        Path logFile = tempDir.resolve("2026-11-26-auditlog.txt");
        assertThat(logFile).exists();
        assertThat(Files.readString(logFile, StandardCharsets.UTF_8))
                .isEqualTo("2026-11-26 08:15:30:123456 - " + BODY + NL);
    }

    @Test
    void handleMessage_ReturnsTrue() throws IOException {
        AuditLogWorker worker = createWorker(tempDir, fixedClock("2026-11-26T08:15:30Z"));

        assertThat(worker.handleMessage("DayHasPassed", BODY)).isTrue();
    }

    @Test
    void handleMessage_ZeroFraction_WritesSixZeros() throws IOException {
        AuditLogWorker worker = createWorker(tempDir, fixedClock("2026-01-02T03:04:05Z"));

        worker.handleMessage("DayHasPassed", BODY);

        assertThat(Files.readString(tempDir.resolve("2026-01-02-auditlog.txt")))
                .startsWith("2026-01-02 03:04:05:000000 - ");
    }

    @Test
    void handleMessage_UsesTwentyFourHourClock() throws IOException {
        AuditLogWorker worker = createWorker(tempDir, fixedClock("2026-11-26T23:59:59.5Z"));

        worker.handleMessage("DayHasPassed", BODY);

        assertThat(Files.readString(tempDir.resolve("2026-11-26-auditlog.txt")))
                .startsWith("2026-11-26 23:59:59:500000 - ");
    }

    @Test
    void handleMessage_TwoMessagesSameDay_AppendsBothLinesInOrder() throws IOException {
        AuditLogWorker worker = createWorker(tempDir, fixedClock("2026-11-26T08:15:30Z"));

        worker.handleMessage("CustomerRegistered", "first");
        worker.handleMessage("VehicleRegistered", "second");

        assertThat(Files.readAllLines(tempDir.resolve("2026-11-26-auditlog.txt")))
                .containsExactly("2026-11-26 08:15:30:000000 - first", "2026-11-26 08:15:30:000000 - second");
    }

    @Test
    void handleMessage_ExistingFile_AppendsWithoutOverwriting() throws IOException {
        Path logFile = tempDir.resolve("2026-11-26-auditlog.txt");
        Files.writeString(logFile, "existing line" + NL);
        AuditLogWorker worker = createWorker(tempDir, fixedClock("2026-11-26T08:15:30Z"));

        worker.handleMessage("DayHasPassed", "new");

        assertThat(Files.readAllLines(logFile))
                .containsExactly("existing line", "2026-11-26 08:15:30:000000 - new");
    }

    @Test
    void handleMessage_DifferentDays_WritesSeparateFiles() throws IOException {
        createWorker(tempDir, fixedClock("2026-11-26T23:59:59Z")).handleMessage("DayHasPassed", "day 1");
        createWorker(tempDir, fixedClock("2026-11-27T00:00:01Z")).handleMessage("DayHasPassed", "day 2");

        assertThat(Files.readAllLines(tempDir.resolve("2026-11-26-auditlog.txt")))
                .containsExactly("2026-11-26 23:59:59:000000 - day 1");
        assertThat(Files.readAllLines(tempDir.resolve("2026-11-27-auditlog.txt")))
                .containsExactly("2026-11-27 00:00:01:000000 - day 2");
    }

    @Test
    void handleMessage_UsesLocalTimeOfClockZone() throws IOException {
        // 23:30 UTC is already the next day in Amsterdam (UTC+1 in November): file name and timestamp
        // follow the local time of the clock's zone.
        Clock amsterdam = Clock.fixed(Instant.parse("2026-11-26T23:30:00Z"), ZoneId.of("Europe/Amsterdam"));
        AuditLogWorker worker = createWorker(tempDir, amsterdam);

        worker.handleMessage("DayHasPassed", BODY);

        assertThat(Files.readString(tempDir.resolve("2026-11-27-auditlog.txt")))
                .startsWith("2026-11-27 00:30:00:000000 - ");
    }

    @Test
    void handleMessage_NonAsciiBody_WritesUtf8WithoutBom() throws IOException {
        AuditLogWorker worker = createWorker(tempDir, fixedClock("2026-11-26T08:15:30Z"));

        worker.handleMessage("CustomerRegistered", "{\"city\":\"Den Haag – Ïjsselmeer €\"}");

        byte[] bytes = Files.readAllBytes(tempDir.resolve("2026-11-26-auditlog.txt"));
        assertThat(bytes[0]).isEqualTo((byte) '2'); // no UTF-8 BOM (EF BB BF) in front
        assertThat(new String(bytes, StandardCharsets.UTF_8)).contains("Den Haag – Ïjsselmeer €");
    }

    @Test
    void handleMessage_ClockPassesMidnightDuringHandling_WritesTimestampToFileOfTheSameDay() throws IOException {
        // The clock steps past midnight after its first read: the line and the file name must both use
        // that first read.
        Clock steppingClock = new SteppingClock(
                Instant.parse("2026-11-26T23:59:59.999999Z"), Instant.parse("2026-11-27T00:00:00Z"));
        AuditLogWorker worker = createWorker(tempDir, steppingClock);

        worker.handleMessage("DayHasPassed", BODY);

        assertThat(Files.readAllLines(tempDir.resolve("2026-11-26-auditlog.txt")))
                .containsExactly("2026-11-26 23:59:59:999999 - " + BODY);
        assertThat(tempDir.resolve("2026-11-27-auditlog.txt")).doesNotExist();
    }

    @Test
    void constructor_MissingDirectory_CreatesIt() {
        Path logPath = tempDir.resolve("var").resolve("log").resolve("auditlog");

        createWorker(logPath, fixedClock("2026-11-26T08:15:30Z"));

        assertThat(logPath).isDirectory();
    }

    @Test
    void start_StartsMessageHandlerWithWorkerAsCallback() {
        AuditLogWorker worker = createWorker(tempDir, fixedClock("2026-11-26T08:15:30Z"));

        worker.start();

        verify(messageHandler).start(worker);
        assertThat(worker.isRunning()).isTrue();
    }

    @Test
    void stop_StopsMessageHandler() {
        AuditLogWorker worker = createWorker(tempDir, fixedClock("2026-11-26T08:15:30Z"));
        worker.start();

        worker.stop();

        verify(messageHandler).stop();
        assertThat(worker.isRunning()).isFalse();
    }

    private AuditLogWorker createWorker(Path logPath, Clock clock) {
        return new AuditLogWorker(messageHandler, new AuditlogWorkerConfig(logPath.toString()), clock);
    }

    private static Clock fixedClock(String instant) {
        return Clock.fixed(Instant.parse(instant), ZoneOffset.UTC);
    }

    /** A UTC clock that returns the given instants one after the other (the last one repeats). */
    private static final class SteppingClock extends Clock {

        private final Instant[] instants;
        private int next;

        SteppingClock(Instant... instants) {
            this.instants = instants;
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            throw new UnsupportedOperationException();
        }

        @Override
        public Instant instant() {
            Instant instant = instants[Math.min(next, instants.length - 1)];
            next++;
            return instant;
        }
    }
}
