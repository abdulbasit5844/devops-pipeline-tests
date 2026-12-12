package pk.edu.comsats.devops;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.api.extension.TestWatcher;

/** Writes one readable line per test to target/test-results.txt; Jenkins puts this file in the email. */
public class ResultsFile implements TestWatcher {
    private static final Path FILE = Path.of("target", "test-results.txt");

    @Override
    public void testSuccessful(ExtensionContext context) {
        write("PASS  " + context.getDisplayName());
    }

    @Override
    public void testFailed(ExtensionContext context, Throwable cause) {
        String reason = String.valueOf(cause.getMessage()).lines().findFirst().orElse("");
        write("FAIL  " + context.getDisplayName() + "  -> " + reason);
    }

    private static void write(String line) {
        try {
            Files.createDirectories(FILE.getParent());
            Files.writeString(FILE, line + System.lineSeparator(),
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
