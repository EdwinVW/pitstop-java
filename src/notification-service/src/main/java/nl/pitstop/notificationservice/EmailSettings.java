package nl.pitstop.notificationservice;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * The e-mail settings (host, port, user, password), bound from {@code pitstop.email.*}. User and password
 * are used for SMTP auth; auth is enabled only when a user is configured.
 */
@ConfigurationProperties("pitstop.email")
public record EmailSettings(String host, int port, String user, String pwd) {
}
