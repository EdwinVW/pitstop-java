package nl.pitstop.notificationservice;

import javax.sql.DataSource;

import nl.pitstop.notificationservice.notificationchannels.EmailNotifier;
import nl.pitstop.notificationservice.notificationchannels.SmtpEmailNotifier;
import nl.pitstop.notificationservice.repositories.NotificationRepository;
import nl.pitstop.notificationservice.repositories.SqlServerNotificationRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * The service-specific beans. The RabbitMQ
 * message handler is registered in {@link MessagingConfiguration}.
 */
@Configuration(proxyBeanMethods = false)
class NotificationServiceConfiguration {

    // A singleton. The pooled DataSource comes from spring.datasource.*;
    // the URL and credentials are passed too, because the repository derives the master connection from them.
    @Bean
    NotificationRepository notificationRepository(DataSource dataSource,
            @Value("${spring.datasource.url}") String url,
            @Value("${spring.datasource.username}") String username,
            @Value("${spring.datasource.password}") String password) {
        return new SqlServerNotificationRepository(dataSource, url, username, password);
    }

    @Bean
    EmailNotifier emailNotifier(EmailSettings emailSettings) {
        return new SmtpEmailNotifier(emailSettings.host(), emailSettings.port(), emailSettings.user(),
                emailSettings.pwd());
    }
}
