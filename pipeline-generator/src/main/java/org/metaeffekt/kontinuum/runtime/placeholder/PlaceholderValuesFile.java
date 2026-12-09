package org.metaeffekt.kontinuum.runtime.placeholder;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Reads placeholder values from a line-based {@code KEY=value} file.
 * <p>
 * The format is deliberately literal so that values such as URLs, regular expressions or Windows paths survive
 * unchanged: a line is split at its first {@code =}, the key is trimmed and the value is taken verbatim. Blank lines
 * and lines whose first non-whitespace character is {@code #} are skipped. A single trailing carriage return of a
 * line is removed, so files with CRLF line endings are accepted.
 * <p>
 * Keys must match {@code [A-Za-z_][A-Za-z0-9_.-]*} and must not be used twice. Values must be single-line and must
 * not contain the reserved marker characters of {@link DeferredPlaceholder}.
 */
public final class PlaceholderValuesFile {

    private static final Pattern KEY_PATTERN = Pattern.compile("[A-Za-z_][A-Za-z0-9_.-]*");

    private PlaceholderValuesFile() {
    }

    /**
     * Reads all placeholder values of the given file.
     *
     * @param file the file to read
     * @return the values in file order
     *
     * @throws IOException              if the file cannot be read
     * @throws IllegalArgumentException if the file contains at least one invalid or duplicate entry
     */
    public static Map<String, String> read(File file) throws IOException {
        Map<String, String> values = new LinkedHashMap<>();
        List<String> problems = new ArrayList<>();

        String content = Files.readString(file.toPath(), StandardCharsets.UTF_8);
        String[] lines = content.split("\n", -1);

        for (int index = 0; index < lines.length; index++) {
            int lineNumber = index + 1;
            String line = lines[index];
            if (line.endsWith("\r")) {
                line = line.substring(0, line.length() - 1);
            }
            if (line.trim().isEmpty() || line.trim().startsWith("#")) {
                continue;
            }

            int separator = line.indexOf('=');
            if (separator < 0) {
                problems.add("line " + lineNumber + ": expected 'KEY=value' but found '" + line + "'");
                continue;
            }

            String key = line.substring(0, separator).trim();
            String value = line.substring(separator + 1);

            if (!KEY_PATTERN.matcher(key).matches()) {
                problems.add("line " + lineNumber + ": invalid key '" + key + "'");
                continue;
            }
            if (values.containsKey(key)) {
                problems.add("line " + lineNumber + ": duplicate key '" + key + "'");
                continue;
            }
            if (isInvalidValue(value)) {
                problems.add("line " + lineNumber + ": value of '" + key
                             + "' must be single-line and must not contain reserved characters");
                continue;
            }

            values.put(key, value);
        }

        if (!problems.isEmpty()) {
            throw new IllegalArgumentException("Invalid placeholder values file " + file.getAbsolutePath() + ":"
                                               + System.lineSeparator() + "  - " + String.join(
                    System.lineSeparator() + "  - ", problems));
        }

        return values;
    }

    private static boolean isInvalidValue(String value) {
        return value.indexOf('\r') >= 0
                || value.indexOf('\n') >= 0
                || value.indexOf('\u0000') >= 0
                || DeferredPlaceholder.containsMarker(value);
    }
}
