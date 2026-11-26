package nl.pitstop.notificationservice;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * The e-mail settings (host, port, user, password), bound from {@code pitstop.email.*}. User and password
 * are passed to the notifier, which ignores them (known issue Q1).
 */
@ConfigurationProperties("pitstop.email")
public record EmailSettings(String host, int port, String user, String pwd) {
}
