package nl.pitstop.notificationservice.notificationchannels;

import java.util.Properties;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSenderImpl;

/**
 * Sends plain-text mail over SMTP.
 *
 * <p>The mail sender is built here instead of using Spring Boot's auto-configured {@code JavaMailSender}
 * ({@code spring.mail.*}). Known issue (Q1): it receives the configured credentials and ignores them.
 */
public class SmtpEmailNotifier implements EmailNotifier {

    private static final Logger log = LoggerFactory.getLogger(SmtpEmailNotifier.class);

    private final String smtpServer;
    private final int smtpPort;
    // Known issue (Q1): stored, but never used (see the constructor).
    @SuppressWarnings({"unused", "FieldCanBeLocal"})
    private final String userName;
    @SuppressWarnings({"unused", "FieldCanBeLocal"})
    private final String password;
    private final JavaMailSenderImpl client;

    public SmtpEmailNotifier(String smtpServer, int smtpPort, String userName, String password) {
        this.smtpServer = smtpServer;
        this.smtpPort = smtpPort;
        this.userName = userName;
        this.password = password;
        this.client = createClient();
    }

    @Override
    public void sendEmail(String to, String from, String subject, String body) {
        SimpleMailMessage mailMessage = new SimpleMailMessage();
        mailMessage.setFrom(from);
        mailMessage.setTo(to);
        mailMessage.setText(body);
        mailMessage.setSubject(subject);

        // Known issue (Q21): there is no retry, a send failure is swallowed without being logged, "sent" is
        // logged anyway, and the worker goes on to delete the jobs.
        try {
            client.send(mailMessage);
        } catch (RuntimeException ex) {
            // Swallowed on purpose (Q21), see above.
        }
        log.atInfo()
                .addKeyValue("Recipient", to)
                .log("Notification mail sent to {}.", to);
    }

    private JavaMailSenderImpl createClient() {
        JavaMailSenderImpl sender = new JavaMailSenderImpl();
        sender.setHost(smtpServer);
        sender.setPort(smtpPort);

        // Known issue (Q1): the credentials are the string literals "_username" and "_password" instead of
        // the configured user name and password.
        sender.setUsername("_username");
        sender.setPassword("_password");

        Properties properties = new Properties();
        // Known issue (Q1): mail.smtp.auth=false means the credentials above are never sent. MailDev (without
        // incoming credentials) does not advertise AUTH in its EHLO response anyway (it advertises PIPELINING,
        // 8BITMIME, SMTPUTF8 and STARTTLS only), so against MailDev this makes no difference.
        properties.put("mail.smtp.auth", "false");
        // No STARTTLS (MailDev offers it); that is JavaMail's default, made explicit here.
        properties.put("mail.smtp.starttls.enable", "false");
        sender.setJavaMailProperties(properties);
        return sender;
    }
}
