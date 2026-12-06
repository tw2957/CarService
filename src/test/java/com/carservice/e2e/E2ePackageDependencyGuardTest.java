package com.carservice.e2e;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Tag;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertTrue;

@Tag("e2e")
class E2ePackageDependencyGuardTest {
    private static final Pattern FORBIDDEN_IMPORT = Pattern.compile(
            "^\\s*import\\s+com\\.carservice\\.(service|manager|repository|domain)(\\.|;)"
    );

    @Test
    void e2eSourcesDoNotImportApplicationInternals() throws IOException {
        // Given
        Path packageDirectory = Path.of("src", "test", "java", "com", "carservice", "e2e");

        // When
        List<String> forbiddenImports;
        try (Stream<Path> sourceFiles = Files.walk(packageDirectory)) {
            forbiddenImports = sourceFiles
                    .filter(path -> path.toString().endsWith(".java"))
                    .flatMap(path -> {
                        try {
                            return Files.readAllLines(path).stream()
                                    .filter(line -> FORBIDDEN_IMPORT.matcher(line).find())
                                    .map(line -> path + ": " + line);
                        } catch (IOException exception) {
                            throw new UncheckedIOException(exception);
                        }
                    })
                    .toList();
        }

        // Then
        assertTrue(forbiddenImports.isEmpty(), () -> "Forbidden E2E imports: " + forbiddenImports);
    }
}
