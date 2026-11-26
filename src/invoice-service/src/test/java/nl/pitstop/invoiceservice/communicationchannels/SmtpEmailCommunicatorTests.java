package nl.pitstop.invoiceservice.communicationchannels;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.util.List;

import jakarta.mail.BodyPart;
import jakarta.mail.MessagingException;
import jakarta.mail.Part;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeBodyPart;
import jakarta.mail.internet.MimeMessage;
import jakarta.mail.internet.MimeMultipart;
import org.junit.jupiter.api.Test;
import org.springframework.mail.javamail.JavaMailSenderImpl;

/**
 * Tests of the MIME structure (see the class comment of {@link SmtpEmailCommunicator}), of the known issue that send failures are swallowed, and of
 * the mail sender configuration.
 */
class SmtpEmailCommunicatorTests {

    private static final byte[] BANNER = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 0x00, 0x01, 0x02};

    private final SmtpEmailCommunicator sut = new SmtpEmailCommunicator("localhost", 25, "mailuser", "secret");

    @Test
    void createMimeMessage_AsciiHtmlBody_HasTheExpectedStructure() throws Exception {
        // act
        MimeMessage mime = roundTrip(sut.createMimeMessage(message("<html><body>\nJan Jansen<br/>\n</body></html>\n")));

        // assert
        assertThat(mime.getFrom()[0].toString()).isEqualTo("invoicing@pitstop.nl");
        assertThat(mime.getAllRecipients()[0].toString()).isEqualTo("pitstop@prestoprint.nl");
        assertThat(mime.getSubject()).isEqualTo("Pitstop Garage Invoice #20261126015000-3f8a");
        assertThat(mime.getContentType()).startsWith("multipart/mixed");
        MimeMultipart mixed = (MimeMultipart) mime.getContent();
        assertThat(mixed.getCount()).isEqualTo(2);

        BodyPart body = mixed.getBodyPart(0);
        assertThat(body.getContentType()).isEqualTo("text/html; charset=us-ascii");
        // base64, see SmtpEmailCommunicator.createBodyPart
        assertThat(((MimeBodyPart) body).getEncoding()).isEqualTo("base64");

        MimeBodyPart banner = (MimeBodyPart) mixed.getBodyPart(1);
        assertThat(banner.getContentType()).isEqualTo("application/octet-stream; name=banner.jpg");
        assertThat(banner.getEncoding()).isEqualTo("base64");
        assertThat(banner.getDisposition()).isEqualTo(Part.INLINE);
        assertThat(banner.getContentID()).isEqualTo("<banner.jpg>");
        assertThat(banner.getInputStream().readAllBytes()).isEqualTo(BANNER);
    }

    @Test
    void createMimeMessage_AsciiHtmlBody_KeepsTheBareLineFeedsOnTheWire() throws Exception {
        // arrange: the body has bare "\n" line endings (AppendLine on Linux)
        String html = "<html><body style='width: 1150px;'>\n<img src='cid:banner.jpg' alt='Pitstop Garage'>\n</body></html>\n";

        // act
        MimeMessage parsed = roundTrip(sut.createMimeMessage(message(html)));

        // assert: the decoded body is exactly the original, without CRs
        BodyPart body = ((MimeMultipart) parsed.getContent()).getBodyPart(0);
        assertThat(body.getInputStream().readAllBytes()).isEqualTo(html.getBytes(StandardCharsets.US_ASCII));
        assertThat(body.getContent()).isEqualTo(html);
    }

    @Test
    void createMimeMessage_NonAsciiHtmlBody_UsesUtf8AndBase64() throws Exception {
        // arrange
        String html = "Dear Zoë Müller,<br/><br/>\n";

        // act
        MimeMessage mime = roundTrip(sut.createMimeMessage(message(html)));

        // assert
        BodyPart body = ((MimeMultipart) mime.getContent()).getBodyPart(0);
        assertThat(body.getContentType()).isEqualTo("text/html; charset=utf-8");
        assertThat(((MimeBodyPart) body).getEncoding()).isEqualTo("base64");
        assertThat(body.getContent()).isEqualTo(html);
    }

    @Test
    void sendEmail_SmtpServerUnreachable_SwallowsTheError_Q21() throws IOException {
        // arrange: a port nobody listens on
        int freePort;
        try (ServerSocket socket = new ServerSocket(0)) {
            freePort = socket.getLocalPort();
        }
        SmtpEmailCommunicator unreachable = new SmtpEmailCommunicator("localhost", freePort, "mailuser", "secret");

        // act + assert: no exception reaches the worker (and "sent" is logged anyway)
        assertThatCode(() -> unreachable.sendEmail(message("<html><body></body></html>\n"))).doesNotThrowAnyException();
    }

    @Test
    void constructor_UserConfigured_UsesTheConfiguredCredentialsWithAuth() {
        // act
        JavaMailSenderImpl client = sut.client();

        // assert
        assertThat(client.getHost()).isEqualTo("localhost");
        assertThat(client.getPort()).isEqualTo(25);
        assertThat(client.getUsername()).isEqualTo("mailuser");
        assertThat(client.getPassword()).isEqualTo("secret");
        assertThat(client.getJavaMailProperties().getProperty("mail.smtp.auth")).isEqualTo("true");
    }

    @Test
    void constructor_NoUserConfigured_DisablesAuth() {
        for (String userName : new String[] {null, "", "  "}) {
            // act
            JavaMailSenderImpl client = new SmtpEmailCommunicator("localhost", 25, userName, "secret").client();

            // assert
            assertThat(client.getUsername()).isNull();
            assertThat(client.getPassword()).isNull();
            assertThat(client.getJavaMailProperties().getProperty("mail.smtp.auth")).isEqualTo("false");
        }
    }

    private static MailMessage message(String body) {
        return new MailMessage("invoicing@pitstop.nl", "pitstop@prestoprint.nl",
                "Pitstop Garage Invoice #20261126015000-3f8a", body, true,
                List.of(new Attachment("banner.jpg", BANNER, "banner.jpg", true)));
    }

    private static byte[] toBytes(MimeMessage mime) throws MessagingException, IOException {
        mime.saveChanges(); // runs updateHeaders, as sending does
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        mime.writeTo(out);
        return out.toByteArray();
    }

    private static MimeMessage roundTrip(MimeMessage mime) throws MessagingException, IOException {
        return roundTrip(toBytes(mime));
    }

    private static MimeMessage roundTrip(byte[] raw) throws MessagingException {
        return new MimeMessage(Session.getInstance(System.getProperties()), new ByteArrayInputStream(raw));
    }
}
