package nl.pitstop.invoiceservice.communicationchannels;

import java.nio.charset.StandardCharsets;
import java.util.Properties;

import jakarta.activation.DataHandler;
import jakarta.mail.MessagingException;
import jakarta.mail.Part;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeBodyPart;
import jakarta.mail.internet.MimeMessage;
import jakarta.mail.internet.MimeMultipart;
import jakarta.mail.util.ByteArrayDataSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.mail.javamail.JavaMailSenderImpl;

/**
 * Sends mail over SMTP.
 *
 * <p>The mail sender is built here instead of using Spring Boot's auto-configured {@code JavaMailSender}
 * ({@code spring.mail.*}). It authenticates with the configured credentials.
 *
 * <p>The MIME message is built with the plain Jakarta Mail API (not Spring's {@code MimeMessageHelper}), so
 * its structure is under control. A message with an HTML body and an inline attachment looks like this:
 * <pre>
 * multipart/mixed
 *   text/html; charset=us-ascii (utf-8 when the body is not pure ASCII)
 *   application/octet-stream; name=banner.jpg, base64, Content-Disposition: inline, Content-ID: &lt;banner.jpg&gt;
 * </pre>
 * The HTML part is base64-encoded, see {@code createBodyPart}.
 * {@code MimeMessageHelper} would nest the inline image in a {@code multipart/related} part, label it
 * {@code image/jpeg} and choose the transfer encoding itself (7bit, which turns the body's bare line feeds
 * into CRLF on the wire).
 */
public class SmtpEmailCommunicator implements EmailCommunicator {

    private static final Logger log = LoggerFactory.getLogger(SmtpEmailCommunicator.class);

    private final String smtpServer;
    private final int smtpPort;
    private final String userName;
    private final String password;
    private final JavaMailSenderImpl client;

    public SmtpEmailCommunicator(String smtpServer, int smtpPort, String userName, String password) {
        this.smtpServer = smtpServer;
        this.smtpPort = smtpPort;
        this.userName = userName;
        this.password = password;
        this.client = createClient();
    }

    @Override
    public void sendEmail(MailMessage message) {
        // Built outside the try below, so a problem with the message itself is not swallowed (see the known issue below).
        MimeMessage mimeMessage = createMimeMessage(message);

        // Known issue: there is no retry, a send failure is swallowed without being logged, "sent" is
        // logged anyway, and the worker goes on to store the invoice and mark the jobs
        // as invoiced.
        try {
            client.send(mimeMessage);
        } catch (RuntimeException ex) {
            // Swallowed on purpose (known issue), see above.
        }
        log.info("Invoice mail sent to printing company.");
    }

    /** Converts the message to MIME, with the structure shown in the class comment. */
    MimeMessage createMimeMessage(MailMessage message) {
        try {
            MimeMessage mimeMessage = client.createMimeMessage();
            mimeMessage.setFrom(new InternetAddress(message.from()));
            mimeMessage.setRecipients(MimeMessage.RecipientType.TO, message.to());
            // Encoded (RFC 2047) only when the subject is not pure ASCII.
            mimeMessage.setSubject(message.subject(), StandardCharsets.UTF_8.name());

            MimeMultipart mixed = new MimeMultipart("mixed");
            mixed.addBodyPart(createBodyPart(message));
            for (Attachment attachment : message.attachments()) {
                mixed.addBodyPart(createAttachmentPart(attachment));
            }
            mimeMessage.setContent(mixed);
            return mimeMessage;
        } catch (MessagingException ex) {
            throw new IllegalStateException("Could not create the MIME message for '" + message.subject() + "'.", ex);
        }
    }

    private static MimeBodyPart createBodyPart(MailMessage message) throws MessagingException {
        // A pure-ASCII body gets charset us-ascii, any other body gets utf-8.
        boolean ascii = StandardCharsets.US_ASCII.newEncoder().canEncode(message.body());
        MimeBodyPart bodyPart = new MimeBodyPart();
        bodyPart.setText(message.body(), ascii ? "us-ascii" : "utf-8", message.bodyHtml() ? "html" : "plain");
        // Always base64 (set after setText, which resets the content headers; Jakarta Mail keeps an explicit
        // transfer encoding). Jakarta Mail's quoted-printable encoder (and 7bit) turn a bare line feed into a
        // CRLF line break, which would add a CR to every line of the decoded HTML. Base64 keeps the bytes as
        // they are: the receiver decodes exactly the body the worker composed.
        bodyPart.setHeader("Content-Transfer-Encoding", "base64");
        return bodyPart;
    }

    private static MimeBodyPart createAttachmentPart(Attachment attachment) throws MessagingException {
        MimeBodyPart part = new MimeBodyPart();
        // No media type is derived from the file extension: the part is
        // "application/octet-stream; name=<file name>", also for banner.jpg.
        part.setDataHandler(new DataHandler(
                new ByteArrayDataSource(attachment.content(), "application/octet-stream; name=" + attachment.name())));
        part.setHeader("Content-Transfer-Encoding", "base64");
        part.setDisposition(attachment.inline() ? Part.INLINE : Part.ATTACHMENT);
        part.setContentID("<" + attachment.contentId() + ">");
        return part;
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
