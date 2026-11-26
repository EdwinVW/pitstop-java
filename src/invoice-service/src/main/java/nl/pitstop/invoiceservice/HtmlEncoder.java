package nl.pitstop.invoiceservice;

/**
 * Encodes text for use in HTML (element content and quoted attribute values).
 *
 * <p>Written by hand instead of taking a dependency: Spring's {@code HtmlUtils} lives in spring-web, which the
 * InvoiceService does not use, and only these five characters need encoding. Other characters (including
 * non-ASCII) are kept as is, because the mail body is sent as UTF-8.
 */
public final class HtmlEncoder {

    private HtmlEncoder() {
    }

    /** Returns the value with {@code & < > " '} replaced by character references; {@code null} gives "". */
    public static String encode(String value) {
        if (value == null) {
            return "";
        }
        StringBuilder encoded = new StringBuilder(value.length());
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '&' -> encoded.append("&amp;");
                case '<' -> encoded.append("&lt;");
                case '>' -> encoded.append("&gt;");
                case '"' -> encoded.append("&quot;");
                case '\'' -> encoded.append("&#39;");
                default -> encoded.append(c);
            }
        }
        return encoded.toString();
    }
}
