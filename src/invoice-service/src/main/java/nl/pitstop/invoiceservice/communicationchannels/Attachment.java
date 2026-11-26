package nl.pitstop.invoiceservice.communicationchannels;

/**
 * A mail attachment.
 *
 * <p>The content is read when the attachment is created: a missing file fails while the worker composes the mail, not while the
 * communicator sends it (where known issue Q21 would swallow the error).
 *
 * @param name      the file name, e.g. {@code banner.jpg}
 * @param content   the file content (a record with an array component: equality is by reference; it is
 *                  never compared)
 * @param contentId the Content-ID the HTML refers to with {@code cid:<contentId>}, without angle brackets
 * @param inline    {@code true} for {@code Content-Disposition: inline}
 */
public record Attachment(String name, byte[] content, String contentId, boolean inline) {
}
