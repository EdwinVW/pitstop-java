package nl.pitstop.invoiceservice;

import javax.sql.DataSource;

import nl.pitstop.invoiceservice.communicationchannels.EmailCommunicator;
import nl.pitstop.invoiceservice.communicationchannels.SmtpEmailCommunicator;
import nl.pitstop.invoiceservice.repositories.InvoiceRepository;
import nl.pitstop.invoiceservice.repositories.PostgresInvoiceRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * The service-specific beans. The RabbitMQ
 * message handler is registered in {@link MessagingConfiguration}.
 */
@Configuration(proxyBeanMethods = false)
class InvoiceServiceConfiguration {

    // A singleton. The pooled DataSource comes from spring.datasource.*;
    // the URL and credentials are passed too, because the repository creates the database
    // through the postgres maintenance database.
    @Bean
    InvoiceRepository invoiceRepository(DataSource dataSource,
            @Value("${spring.datasource.url}") String url,
            @Value("${spring.datasource.username}") String username,
            @Value("${spring.datasource.password}") String password) {
        return new PostgresInvoiceRepository(dataSource, url, username, password);
    }

    @Bean
    EmailCommunicator emailCommunicator(EmailSettings emailSettings) {
        return new SmtpEmailCommunicator(emailSettings.host(), emailSettings.port(), emailSettings.user(),
                emailSettings.pwd());
    }
}
