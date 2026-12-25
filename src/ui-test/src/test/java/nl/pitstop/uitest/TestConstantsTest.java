package nl.pitstop.uitest;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class TestConstantsTest {

    private static final String PROPERTY = "pitstop.uitest.test-only-setting";
    // An environment variable that is certainly not set.
    private static final String ENVIRONMENT_VARIABLE = "PITSTOP_UITEST_TESTONLYSETTING_NOT_SET";

    @AfterEach
    void clearProperty() {
        System.clearProperty(PROPERTY);
    }

    @Test
    void setting_NothingSet_ReturnsDefault() {
        assertThat(TestConstants.setting(PROPERTY, ENVIRONMENT_VARIABLE, "default")).isEqualTo("default");
    }

    @Test
    void setting_SystemPropertySet_ReturnsSystemProperty() {
        System.setProperty(PROPERTY, "from-property");

        assertThat(TestConstants.setting(PROPERTY, ENVIRONMENT_VARIABLE, "default")).isEqualTo("from-property");
    }

    @Test
    void setting_BlankSystemProperty_ReturnsDefault() {
        System.setProperty(PROPERTY, " ");

        assertThat(TestConstants.setting(PROPERTY, ENVIRONMENT_VARIABLE, "default")).isEqualTo("default");
    }

    @Test
    void defaults_AreTheDocumentedValues() {
        // Only meaningful when nothing is overridden (a plain "mvn test").
        if (System.getProperty("pitstop.uitest.start-url") == null && System.getenv("PITSTOP_UITEST_STARTURL") == null) {
            assertThat(TestConstants.PITSTOP_START_URL).hasToString("http://localhost:7005");
        }
        if (System.getProperty("pitstop.uitest.sql-url") == null && System.getenv("PITSTOP_UITEST_SQLURL") == null) {
            assertThat(TestConstants.SQL_URL).isEqualTo("jdbc:postgresql://localhost:5433/postgres");
        }
        assertThat(TestConstants.EVENT_PROCESSING_DELAY).hasSeconds(2);
        assertThat(TestConstants.DATABASE_CLEANUP_DELAY).hasSeconds(1);
    }
}
