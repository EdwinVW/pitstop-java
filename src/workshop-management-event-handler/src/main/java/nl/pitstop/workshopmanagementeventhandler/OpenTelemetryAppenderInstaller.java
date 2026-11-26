package nl.pitstop.workshopmanagementeventhandler;

import io.opentelemetry.api.OpenTelemetry;
import io.opentelemetry.instrumentation.logback.appender.v1_0.OpenTelemetryAppender;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.stereotype.Component;

/**
 * Connects the OpenTelemetry Logback appender (declared in {@code logback-spring.xml}) to the
 * OpenTelemetry SDK that Spring Boot configures, so log events are exported over OTLP to Seq (ADR-0008).
 *
 * <p><b>Required:</b> Spring Boot creates the SDK and the OTLP log exporter, but it does not install the
 * appender. Without this call the appender has no SDK to hand its events to, and nothing reaches Seq
 * (silently). Events logged before the install (during startup) are buffered by the appender and sent
 * once it is installed (up to {@code numLogsCapturedBeforeOtelInstall}, default 1000).
 */
@Component
class OpenTelemetryAppenderInstaller implements InitializingBean {

    private final OpenTelemetry openTelemetry;

    OpenTelemetryAppenderInstaller(OpenTelemetry openTelemetry) {
        this.openTelemetry = openTelemetry;
    }

    @Override
    public void afterPropertiesSet() {
        OpenTelemetryAppender.install(openTelemetry);
    }
}
