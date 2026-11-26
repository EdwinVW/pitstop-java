package nl.pitstop.invoiceservice.communicationchannels;

import java.util.List;

/**
 * A mail message, with the parts the InvoiceService uses. The worker composes the
 * message, the {@link EmailCommunicator} turns it into MIME and sends it.
 *
 * <p>Why not a JavaMail {@code MimeMessage}: creating one needs the mail session of the sender, which the
 * worker does not (and should not) have; and this record keeps the worker tests free of MIME parsing.
 *
 * @param bodyHtml    {@code true} for an HTML body
 * @param attachments the attachments, in order
 */
public record MailMessage(String from, String to, String subject, String body, boolean bodyHtml,
        List<Attachment> attachments) {
}
