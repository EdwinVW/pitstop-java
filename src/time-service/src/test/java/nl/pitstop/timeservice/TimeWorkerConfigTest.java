package nl.pitstop.timeservice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.time.Duration;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.bind.BindException;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.MapConfigurationPropertySource;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.core.env.SystemEnvironmentPropertySource;
import org.springframework.core.io.ClassPathResource;
import org.springframework.mock.env.MockEnvironment;

/** Proves the binding of {@code pitstop.time.*} (incl. the defaults and env-var overrides). */
class TimeWorkerConfigTest {

    @Test
    void applicationYml_Defaults_AreTenSecondsAndOneDay() throws IOException {
        MockEnvironment environment = new MockEnvironment();
        new YamlPropertySourceLoader()
                .load("application.yml", new ClassPathResource("application.yml"))
                .forEach(environment.getPropertySources()::addLast);

        TimeWorkerConfig config = bind(Binder.get(environment));

        assertThat(config.checkInterval()).isEqualTo(Duration.ofSeconds(10));
        assertThat(config.dayLength()).isEqualTo(Duration.ofDays(1));
    }

    @Test
    void bind_KebabCaseProperties_ParsesSpringDurations() {
        Binder binder = new Binder(new MapConfigurationPropertySource(Map.of(
                "pitstop.time.check-interval", "2s",
                "pitstop.time.day-length", "PT30S")));

        TimeWorkerConfig config = bind(binder);

        assertThat(config).isEqualTo(new TimeWorkerConfig(Duration.ofSeconds(2), Duration.ofSeconds(30)));
    }

    @Test
    void bind_EnvironmentVariables_OverrideYamlValues() {
        // The variables docker-compose.yml documents for a shorter day. Spring only applies the env-var naming rules to
        // the property source named "systemEnvironment"; CHECKINTERVAL matches check-interval because the
        // relaxed form drops the dashes.
        MockEnvironment environment = new MockEnvironment()
                .withProperty("pitstop.time.check-interval", "10s")
                .withProperty("pitstop.time.day-length", "1d");
        environment.getPropertySources().addFirst(new SystemEnvironmentPropertySource(
                StandardEnvironment.SYSTEM_ENVIRONMENT_PROPERTY_SOURCE_NAME,
                Map.of("PITSTOP_TIME_CHECKINTERVAL", "2s", "PITSTOP_TIME_DAYLENGTH", "30s")));

        TimeWorkerConfig config = bind(Binder.get(environment));

        assertThat(config).isEqualTo(new TimeWorkerConfig(Duration.ofSeconds(2), Duration.ofSeconds(30)));
    }

    @Test
    void bind_SettingMissing_FailsWithThePropertyName() {
        Binder binder = new Binder(new MapConfigurationPropertySource(Map.of(
                "pitstop.time.check-interval", "10s")));

        assertThatThrownBy(() -> bind(binder))
                .isInstanceOf(BindException.class)
                .rootCause()
                .hasMessageContaining("pitstop.time.day-length");
    }

    @Test
    void constructor_ZeroOrNegativeDuration_IsRejected() {
        assertThatThrownBy(() -> new TimeWorkerConfig(Duration.ZERO, Duration.ofDays(1)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("pitstop.time.check-interval");
        assertThatThrownBy(() -> new TimeWorkerConfig(Duration.ofSeconds(10), Duration.ofSeconds(-1)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("pitstop.time.day-length");
    }

    /** Binds the way {@code @ConfigurationProperties} does for a record: through its constructor. */
    private static TimeWorkerConfig bind(Binder binder) {
        return binder.bindOrCreate("pitstop.time", TimeWorkerConfig.class);
    }
}
