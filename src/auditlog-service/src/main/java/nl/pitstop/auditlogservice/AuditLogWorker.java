package nl.pitstop.auditlogservice;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

import nl.pitstop.infrastructure.messaging.MessageHandler;
import nl.pitstop.infrastructure.messaging.MessageHandlerCallback;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.SmartLifecycle;
import org.springframework.stereotype.Component;

/**
 * Writes every message from the {@code Auditlog} queue to a daily audit-log file and to the log.
 *
 * <p>A {@link SmartLifecycle} bean and the {@code MessageHandlerCallback}: Spring calls {@link #start()} after
 * all beans are created, and {@link #stop()} on shutdown.
 *
 * <p>Per message it appends the line {@code yyyy-MM-dd HH:mm:ss:SSSSSS - <body>} (plus the platform line
 * separator) to {@code <path>/<yyyy-MM-dd>-auditlog.txt}, in UTF-8 without BOM.
 */
@Component
public class AuditLogWorker implements SmartLifecycle, MessageHandlerCallback {

    private static final Logger log = LoggerFactory.getLogger(AuditLogWorker.class);

    // SSSSSS: the fraction with 6 digits, truncated. Note the ':' (not '.') before the fraction.
    static final DateTimeFormatter LINE_TIMESTAMP_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss:SSSSSS");
    static final DateTimeFormatter FILE_DATE_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private final MessageHandler messageHandler;
    private final Path logPath;
    private final Clock clock;
    private volatile boolean running;

    public AuditLogWorker(MessageHandler messageHandler, AuditlogWorkerConfig config, Clock clock) {
        this.messageHandler = messageHandler;
        this.logPath = Path.of(config.path());
        this.clock = clock;

        // The directory is created in the constructor (so at startup) when it is missing.
        try {
            Files.createDirectories(logPath);
        } catch (IOException ex) {
            throw new UncheckedIOException("Unable to create the audit-log directory " + logPath, ex);
        }
    }

    /** Connect to RabbitMQ (with retries, see the messaging library) and start receiving messages. */
    @Override
    public void start() {
        messageHandler.start(this);
        running = true;
    }

    @Override
    public void stop() {
        messageHandler.stop();
        running = false;
    }

    @Override
    public boolean isRunning() {
        return running;
    }

    /**
     * Append the message to today's audit-log file and log it.
     *
     * <p>An {@link IOException} (e.g. the file cannot be written) propagates to the message handler, which
     * logs it and leaves the message unacknowledged (known issue Q13).
     *
     * @return always {@code true}: every message is acknowledged once it is written
     */
    @Override
    public boolean handleMessage(String messageType, String body) throws IOException {
        // Known issue (Q29): the clock is read twice, once for the line and once for the file name,
        // so a message handled exactly at midnight can end up with yesterday's timestamp in today's file.
        String logMessage = LocalDateTime.now(clock).format(LINE_TIMESTAMP_FORMAT) + " - " + body
                + System.lineSeparator();
        Path logFile = logPath.resolve(LocalDateTime.now(clock).format(FILE_DATE_FORMAT) + "-auditlog.txt");
        Files.writeString(logFile, logMessage, StandardCharsets.UTF_8,
                StandardOpenOption.CREATE, StandardOpenOption.APPEND);

        // The key/value pairs become the structured properties MessageType and Body in Seq.
        log.atInfo()
                .addKeyValue("MessageType", messageType)
                .addKeyValue("Body", body)
                .log("{} - {}", messageType, body);
        return true;
    }
}
