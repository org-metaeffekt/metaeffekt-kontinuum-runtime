package org.metaeffekt.kontinuum.runtime.placeholder;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fasterxml.jackson.databind.node.TextNode;
import lombok.extern.slf4j.Slf4j;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Resolves the {@code ${KEY}} placeholders of a pipeline configuration document.
 * <p>
 * The resolver walks the parsed YAML document and replaces the placeholders of every string value. Object keys are
 * left untouched, so a placeholder can only change the content of an existing string, never the structure of the
 * document.
 * <p>
 * Resolution order for a placeholder:
 * <ol>
 *   <li>an explicitly provided value, which also overrides the built-in {@code name} and {@code version}
 *       placeholders of {@code urlResolver.urlPattern},</li>
 *   <li>the built-in {@code name} and {@code version} placeholders inside {@code urlResolver.urlPattern}, which are
 *       left in place for the configuration loader to resolve from the asset,</li>
 *   <li>otherwise the placeholder is reported as missing and generation fails.</li>
 * </ol>
 * A literal {@code ${...}} is written as {@code $${...}}.
 * <p>
 * When sensitive placeholders are deferred, their values are not written into the resolved document. Instead a
 * {@link DeferredPlaceholder} reference is left behind, which the generators translate into a reference that is
 * resolved by the execution environment. Deferring is not possible for fields that the generators need to compute
 * names, paths and dependencies; using a sensitive placeholder there is reported as a problem.
 */
@Slf4j
public class PipelinePlaceholderResolver {

    /** Prefix that marks a provided key as sensitive regardless of the field it is used in. */
    public static final String SECRET_KEY_PREFIX = "AE_SECRET_";

    private static final Pattern KEY_PATTERN = Pattern.compile("[A-Za-z_][A-Za-z0-9_.-]*");
    private static final Pattern SHELL_VARIABLE_PATTERN = Pattern.compile("[A-Za-z_][A-Za-z0-9_]*");

    private static final Set<String> BUILTIN_KEYS = Set.of("name", "version");
    private static final String URL_PATTERN_FIELD = "urlPattern";
    private static final String URL_RESOLVER_FIELD = "urlResolver";

    private static final Set<String> SENSITIVE_FIELDS = Set.of("username", "password", "token", "headerValue");

    private static final Set<String> STRUCTURAL_FIELDS = Set.of(
            "id", "name", "version", "tenant", "reference", "context", "assessmentId", "inventory",
            "url", "urlPattern", "assetIds", "types", "locales");

    private final Map<String, String> values;
    private final boolean deferSensitivePlaceholders;

    private final List<String> problems = new ArrayList<>();
    private final Map<String, List<String>> missingKeys = new LinkedHashMap<>();
    private final Set<String> usedKeys = new LinkedHashSet<>();

    /**
     * Creates a resolver for the given placeholder values.
     *
     * @param placeholderValues         the explicitly provided placeholder values, may be empty
     * @param deferSensitivePlaceholders whether sensitive placeholders are replaced by deferred references instead
     *                                   of their values
     */
    public PipelinePlaceholderResolver(Map<String, String> placeholderValues, boolean deferSensitivePlaceholders) {
        this.values = placeholderValues == null
                ? new LinkedHashMap<>()
                : new LinkedHashMap<>(placeholderValues);
        this.deferSensitivePlaceholders = deferSensitivePlaceholders;

        for (String key : this.values.keySet()) {
            if (!KEY_PATTERN.matcher(key).matches()) {
                problems.add("provided value key '" + key + "' is not a valid placeholder name");
            }
        }
    }

    /**
     * Resolves all placeholders of the given document in place.
     *
     * @param root the root node of the parsed pipeline configuration, may be null
     *
     * @throws PlaceholderResolutionException if at least one placeholder cannot be resolved
     */
    public void resolve(JsonNode root) {
        if (root != null && !root.isNull()) {
            resolveNode(root, "", new ArrayList<>());
        }

        for (Map.Entry<String, List<String>> entry : missingKeys.entrySet()) {
            problems.add("missing value for placeholder '${" + entry.getKey() + "}' used at "
                         + String.join(", ", entry.getValue()));
        }

        if (!problems.isEmpty()) {
            throw new PlaceholderResolutionException(problems);
        }

        for (String key : getUnusedKeys()) {
            log.warn("Provided placeholder value '{}' is not used by the pipeline configuration.", key);
        }
    }

    /**
     * The provided keys that are referenced by the resolved document.
     *
     * @return the used keys in order of first use
     */
    public Set<String> getUsedKeys() {
        return Collections.unmodifiableSet(new LinkedHashSet<>(usedKeys));
    }

    /**
     * The provided keys that are not referenced by the resolved document.
     *
     * @return the unused keys in the order they were provided
     */
    public Set<String> getUnusedKeys() {
        Set<String> unused = new LinkedHashSet<>(values.keySet());
        unused.removeAll(usedKeys);
        return unused;
    }

    private void resolveNode(JsonNode node, String path, List<String> fields) {
        if (node == null || node.isNull()) {
            return;
        }

        if (node.isObject()) {
            ObjectNode object = (ObjectNode) node;
            List<String> fieldNames = new ArrayList<>();
            object.fieldNames().forEachRemaining(fieldNames::add);

            for (String fieldName : fieldNames) {
                JsonNode child = object.get(fieldName);
                List<String> childFields = new ArrayList<>(fields);
                childFields.add(fieldName);
                String childPath = appendField(path, fieldName);

                if (child != null && child.isTextual()) {
                    object.put(fieldName, resolveText(child.textValue(), childPath, childFields));
                } else {
                    resolveNode(child, childPath, childFields);
                }
            }
        } else if (node.isArray()) {
            ArrayNode array = (ArrayNode) node;
            for (int index = 0; index < array.size(); index++) {
                JsonNode child = array.get(index);
                String childPath = path + "[" + index + "]";

                if (child != null && child.isTextual()) {
                    array.set(index, TextNode.valueOf(resolveText(child.textValue(), childPath, fields)));
                } else {
                    resolveNode(child, childPath, fields);
                }
            }
        }
    }

    private String resolveText(String text, String path, List<String> fields) {
        if (DeferredPlaceholder.containsMarker(text)) {
            problems.add(path + ": contains a reserved placeholder marker character");
            return text;
        }

        StringBuilder resolved = new StringBuilder(text.length());
        int index = 0;

        while (index < text.length()) {
            char current = text.charAt(index);

            if (current == '$' && isEscapedPlaceholder(text, index)) {
                int end = text.indexOf('}', index + 3);
                if (end < 0) {
                    problems.add(path + ": unterminated escaped placeholder");
                    resolved.append(text, index, text.length());
                    return resolved.toString();
                }
                resolved.append(text, index + 1, end + 1);
                index = end + 1;
                continue;
            }

            if (current == '$' && isPlaceholderStart(text, index)) {
                int end = text.indexOf('}', index + 2);
                if (end < 0) {
                    problems.add(path + ": unterminated placeholder");
                    resolved.append(text, index, text.length());
                    return resolved.toString();
                }
                String key = text.substring(index + 2, end);
                resolved.append(resolvePlaceholder(key, path, fields));
                index = end + 1;
                continue;
            }

            resolved.append(current);
            index++;
        }

        return resolved.toString();
    }

    private String resolvePlaceholder(String key, String path, List<String> fields) {
        if (!KEY_PATTERN.matcher(key).matches()) {
            problems.add(path + ": invalid placeholder name '${" + key + "}'");
            return "${" + key + "}";
        }

        if (!values.containsKey(key)) {
            if (isBuiltinPlaceholder(key, fields)) {
                return "${" + key + "}";
            }
            missingKeys.computeIfAbsent(key, ignored -> new ArrayList<>()).add(path);
            return "${" + key + "}";
        }

        usedKeys.add(key);
        String value = values.get(key);

        if (isInvalidValue(value)) {
            problems.add(path + ": value of '${" + key
                         + "}' must be single-line and must not contain reserved characters");
            return "${" + key + "}";
        }

        if (!deferSensitivePlaceholders || !isSensitive(key, fields)) {
            return value;
        }

        if (isStructuralField(fields)) {
            problems.add(path + ": sensitive placeholder '${" + key
                         + "}' cannot be used in a field that is resolved at generation time");
            return "${" + key + "}";
        }

        if (!SHELL_VARIABLE_PATTERN.matcher(key).matches()) {
            problems.add(path + ": sensitive placeholder '${" + key
                         + "}' must be a valid environment variable name");
            return "${" + key + "}";
        }

        return DeferredPlaceholder.encode(key);
    }

    private static boolean isPlaceholderStart(String text, int index) {
        return index + 1 < text.length() && text.charAt(index + 1) == '{';
    }

    private static boolean isEscapedPlaceholder(String text, int index) {
        return index + 2 < text.length() && text.charAt(index + 1) == '$' && text.charAt(index + 2) == '{';
    }

    private static boolean isBuiltinPlaceholder(String key, List<String> fields) {
        return BUILTIN_KEYS.contains(key) && !fields.isEmpty()
                && URL_PATTERN_FIELD.equals(fields.get(fields.size() - 1));
    }

    private static boolean isSensitive(String key, List<String> fields) {
        if (key.startsWith(SECRET_KEY_PREFIX)) {
            return true;
        }
        return isSensitiveField(fields);
    }

    private static boolean isSensitiveField(List<String> fields) {
        if (fields.isEmpty() || !SENSITIVE_FIELDS.contains(fields.get(fields.size() - 1))) {
            return false;
        }
        return fields.contains(URL_RESOLVER_FIELD);
    }

    private static boolean isStructuralField(List<String> fields) {
        for (String field : fields) {
            if (STRUCTURAL_FIELDS.contains(field)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isInvalidValue(String value) {
        return value == null
                || value.indexOf('\r') >= 0
                || value.indexOf('\n') >= 0
                || value.indexOf('\u0000') >= 0
                || DeferredPlaceholder.containsMarker(value);
    }

    private static String appendField(String path, String field) {
        return path.isEmpty() ? field : path + "." + field;
    }
}
