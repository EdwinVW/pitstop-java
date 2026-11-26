package nl.pitstop.invoiceservice;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class HtmlEncoderTest {

    @Test
    void encode_SpecialCharacters_AreReplacedByCharacterReferences() {
        assertThat(HtmlEncoder.encode("<b>&</b> \"x\" 'y'"))
                .isEqualTo("&lt;b&gt;&amp;&lt;/b&gt; &quot;x&quot; &#39;y&#39;");
    }

    @Test
    void encode_AlreadyEncodedText_IsEncodedAgain() {
        // The input is text, not HTML: "&euro;" in a value must show up literally.
        assertThat(HtmlEncoder.encode("&euro;")).isEqualTo("&amp;euro;");
    }

    @Test
    void encode_PlainAndNonAsciiText_IsUnchanged() {
        assertThat(HtmlEncoder.encode("Zoë Müller, 1234 AB – €")).isEqualTo("Zoë Müller, 1234 AB – €");
    }

    @Test
    void encode_EmptyOrNull_GivesEmptyString() {
        assertThat(HtmlEncoder.encode("")).isEmpty();
        assertThat(HtmlEncoder.encode(null)).isEmpty();
    }
}
