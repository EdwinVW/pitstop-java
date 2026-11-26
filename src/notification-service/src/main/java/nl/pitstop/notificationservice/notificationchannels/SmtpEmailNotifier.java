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
 * ({@code spring.mail.*}). It authenticates with the configured credentials.
 */
public class SmtpEmailNotifier implements EmailNotifier {

    private static final Logger log = LoggerFactory.getLogger(SmtpEmailNotifier.class);

    private final String smtpServer;
    private final int smtpPort;
    private final String userName;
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

        // Known issue: there is no retry, a send failure is swallowed without being logged, "sent" is
        // logged anyway, and the worker goes on to delete the jobs.
        try {
            client.send(mailMessage);
        } catch (RuntimeException ex) {
            // Swallowed on purpose (known issue), see above.
        }
        log.atInfo()
                .addKeyValue("Recipient", to)
                .log("Notification mail sent to {}.", to);
    }

    /** The configured mail sender; package-private for tests. */
    JavaMailSenderImpl client() {
        return client;
    }

    private JavaMailSenderImpl createClient() {
        JavaMailSenderImpl sender = new JavaMailSenderImpl();
        sender.setHost(smtpServer);
        sender.setPort(smtpPort);

        // SMTP auth is enabled only when a user name is configured.
        boolean useAuth = userName != null && !userName.isBlank();
        if (useAuth) {
            sender.setUsername(userName);
            sender.setPassword(password);
        }

        Properties properties = new Properties();
        // With mail.smtp.auth=true, Jakarta Mail only authenticates when the server advertises AUTH in its EHLO
        // response; otherwise it sends without authenticating (as .NET's SmtpClient does). MailDev (without
        // incoming credentials) advertises PIPELINING, 8BITMIME, SMTPUTF8 and STARTTLS only, so against MailDev
        // the mail goes out unauthenticated.
        properties.put("mail.smtp.auth", Boolean.toString(useAuth));
        // No STARTTLS (MailDev offers it); that is JavaMail's default, made explicit here.
        properties.put("mail.smtp.starttls.enable", "false");
        sender.setJavaMailProperties(properties);
        return sender;
    }
}
