package org.metaeffekt.kontinuum.runtime.placeholder;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlaceholderValuesFileTest {

    @TempDir
    Path tempDir;

    @Test
    void readsLiteralKeyValueLines() throws IOException {
        Map<String, String> values = read("""
                # comment
                AE_ASSET_URL=https://example.com/a.zip?token=abc
                AE_SECRET_TOKEN=s3cr3t

                  # indented comment
                AE_EMPTY=
                AE_SPACES=  padded value
                """);

        assertEquals(Map.of(
                "AE_ASSET_URL", "https://example.com/a.zip?token=abc",
                "AE_SECRET_TOKEN", "s3cr3t",
                "AE_EMPTY", "",
                "AE_SPACES", "  padded value"), values);
    }

    @Test
    void keepsOrderOfTheFile() throws IOException {
        Map<String, String> values = read("B=2\nA=1\n");

        assertEquals(List.of("B", "A"), List.copyOf(values.keySet()));
    }

    @Test
    void acceptsCarriageReturnLineEndings() throws IOException {
        Map<String, String> values = read("AE_URL=https://example.com\r\nAE_TOKEN=abc\r\n");

        assertEquals("https://example.com", values.get("AE_URL"));
        assertEquals("abc", values.get("AE_TOKEN"));
    }

    @Test
    void acceptsKeysWithDotsAndDashes() throws IOException {
        Map<String, String> values = read("portfolio.manager.url=https://example.com\nmy-key=1\n");

        assertEquals("https://example.com", values.get("portfolio.manager.url"));
        assertEquals("1", values.get("my-key"));
    }

    @Test
    void rejectsLineWithoutSeparator() {
        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                () -> read("AE_URL\n"));

        assertTrue(exception.getMessage().contains("line 1"), exception.getMessage());
    }

    @Test
    void rejectsDuplicateKeys() {
        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                () -> read("AE_URL=a\nAE_URL=b\n"));

        assertTrue(exception.getMessage().contains("duplicate key 'AE_URL'"), exception.getMessage());
    }

    @Test
    void rejectsInvalidKeys() {
        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                () -> read("1AE_URL=a\n"));

        assertTrue(exception.getMessage().contains("invalid key '1AE_URL'"), exception.getMessage());
    }

    @Test
    void rejectsReservedMarkerCharacters() {
        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                () -> read("AE_URL=a" + DeferredPlaceholder.START + "b\n"));

        assertTrue(exception.getMessage().contains("must be single-line"), exception.getMessage());
    }

    @Test
    void reportsAllProblemsAtOnce() {
        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                () -> read("no-separator\nAE_URL=a\nAE_URL=b\n"));

        assertTrue(exception.getMessage().contains("line 1"), exception.getMessage());
        assertTrue(exception.getMessage().contains("line 3"), exception.getMessage());
    }

    private Map<String, String> read(String content) throws IOException {
        File file = tempDir.resolve("placeholders.properties").toFile();
        Files.writeString(file.toPath(), content, StandardCharsets.UTF_8);
        return PlaceholderValuesFile.read(file);
    }
}
