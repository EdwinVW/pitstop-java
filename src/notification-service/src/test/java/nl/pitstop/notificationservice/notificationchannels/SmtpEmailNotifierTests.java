package nl.pitstop.notificationservice.notificationchannels;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.mail.javamail.JavaMailSenderImpl;

/** Tests of the mail sender configuration. */
class SmtpEmailNotifierTests {

    @Test
    void constructor_UserConfigured_UsesTheConfiguredCredentialsWithAuth() {
        // act
        JavaMailSenderImpl client = new SmtpEmailNotifier("mailserver", 25, "mailuser", "secret").client();

        // assert
        assertThat(client.getHost()).isEqualTo("mailserver");
        assertThat(client.getPort()).isEqualTo(25);
        assertThat(client.getUsername()).isEqualTo("mailuser");
        assertThat(client.getPassword()).isEqualTo("secret");
        assertThat(client.getJavaMailProperties().getProperty("mail.smtp.auth")).isEqualTo("true");
    }

    @Test
    void constructor_NoUserConfigured_DisablesAuth() {
        for (String userName : new String[] {null, "", "  "}) {
            // act
            JavaMailSenderImpl client = new SmtpEmailNotifier("mailserver", 25, userName, "secret").client();

            // assert
            assertThat(client.getUsername()).isNull();
            assertThat(client.getPassword()).isNull();
            assertThat(client.getJavaMailProperties().getProperty("mail.smtp.auth")).isEqualTo("false");
        }
    }
}
