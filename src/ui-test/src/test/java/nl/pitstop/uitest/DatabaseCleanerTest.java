package nl.pitstop.uitest;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Offline guard: the cleaner and {@code scripts/clear-databases.sql} must not drift apart. */
class DatabaseCleanerTest {

    // Maven runs the tests with ui-test/ as working directory.
    private static final Path CLEAR_DATABASES_SCRIPT = Path.of("..", "scripts", "clear-databases.sql");

    @Test
    void deleteStatements_MatchClearDatabasesScript() throws IOException {
        List<String> scriptStatements = Files.readAllLines(CLEAR_DATABASES_SCRIPT).stream()
                .map(String::strip)
                .filter(line -> !line.isEmpty() && !line.startsWith("--"))
                .map(line -> line.endsWith(";") ? line.substring(0, line.length() - 1) : line)
                .toList();

        assertThat(DatabaseCleaner.DELETE_STATEMENTS).containsExactlyElementsOf(scriptStatements);
    }
}
