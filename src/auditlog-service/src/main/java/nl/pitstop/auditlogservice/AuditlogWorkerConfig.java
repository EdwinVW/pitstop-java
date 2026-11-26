package nl.pitstop.auditlogservice;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Settings of the {@link AuditLogWorker}.
 *
 * <p>Bound from {@code pitstop.auditlog.*}; override with the environment variable
 * {@code PITSTOP_AUDITLOG_PATH}.
 *
 * @param path directory the daily audit-log files are written to (created when it does not exist)
 */
@ConfigurationProperties("pitstop.auditlog")
public record AuditlogWorkerConfig(String path) {
}
