package org.metaeffekt.kontinuum.runtime.placeholder;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PipelinePlaceholderResolverTest {

    private static final ObjectMapper MAPPER = new ObjectMapper(new YAMLFactory());

    @Test
    void resolvesPlaceholdersInNestedFieldsAndArrays() throws IOException {
        JsonNode root = parse("""
                project:
                  id: '${AE_PROJECT}'
                  assets:
                    - url: '${AE_URL}/archive.zip'
                      tags: ['${AE_TAG}', 'static']
                """);

        resolve(root, Map.of("AE_PROJECT", "p", "AE_URL", "https://example.com", "AE_TAG", "t"), false);

        assertEquals("p", root.get("project").get("id").textValue());
        assertEquals("https://example.com/archive.zip",
                root.get("project").get("assets").get(0).get("url").textValue());
        assertEquals("t", root.get("project").get("assets").get(0).get("tags").get(0).textValue());
        assertEquals("static", root.get("project").get("assets").get(0).get("tags").get(1).textValue());
    }

    @Test
    void resolvesRepeatedPlaceholdersEverywhere() throws IOException {
        JsonNode root = parse("""
                a: '${AE_VALUE}'
                b: 'prefix-${AE_VALUE}-${AE_VALUE}-suffix'
                """);

        resolve(root, Map.of("AE_VALUE", "x"), false);

        assertEquals("x", root.get("a").textValue());
        assertEquals("prefix-x-x-suffix", root.get("b").textValue());
    }

    @Test
    void leavesObjectKeysUntouched() throws IOException {
        JsonNode root = parse("'${AE_KEY}': 'value'\n");

        resolve(root, Map.of("AE_KEY", "resolved", "AE_VALUE", "unused"), false);

        assertEquals("value", root.get("${AE_KEY}").textValue());
    }

    @Test
    void escapedPlaceholderStaysLiteral() throws IOException {
        JsonNode root = parse("""
                literal: '$${AE_URL}'
                mixed: '$${name} and ${AE_URL}'
                """);

        resolve(root, Map.of("AE_URL", "https://example.com"), false);

        assertEquals("${AE_URL}", root.get("literal").textValue());
        assertEquals("${name} and https://example.com", root.get("mixed").textValue());
    }

    @Test
    void missingPlaceholdersAreReportedWithTheirPaths() throws IOException {
        JsonNode root = parse("""
                project:
                  assets:
                    - url: '${AE_URL}'
                      password: '${AE_PASSWORD}'
                """);

        PlaceholderResolutionException exception = assertThrows(PlaceholderResolutionException.class,
                () -> resolve(root, Map.of(), false));

        List<String> problems = exception.getProblems();
        assertEquals(2, problems.size());
        assertTrue(problems.stream().anyMatch(p -> p.contains("${AE_URL}")
                                                   && p.contains("project.assets[0].url")), problems.toString());
        assertTrue(problems.stream().anyMatch(p -> p.contains("${AE_PASSWORD}")
                                                   && p.contains("project.assets[0].password")), problems.toString());
    }

    @Test
    void reportsEveryOccurrenceOfTheSameMissingPlaceholder() throws IOException {
        JsonNode root = parse("a: '${AE_URL}'\nb: '${AE_URL}'\n");

        PlaceholderResolutionException exception = assertThrows(PlaceholderResolutionException.class,
                () -> resolve(root, Map.of(), false));

        assertEquals(1, exception.getProblems().size());
        assertTrue(exception.getProblems().get(0).contains("a, b"), exception.getProblems().toString());
    }

    @Test
    void emptyValueIsAllowed() throws IOException {
        JsonNode root = parse("value: '${AE_EMPTY}'\n");

        resolve(root, Map.of("AE_EMPTY", ""), false);

        assertEquals("", root.get("value").textValue());
    }

    @Test
    void unusedKeysAreReported() throws IOException {
        JsonNode root = parse("value: '${AE_USED}'\n");
        PipelinePlaceholderResolver resolver = new PipelinePlaceholderResolver(
                Map.of("AE_USED", "1", "AE_UNUSED", "2"), false);

        resolver.resolve(root);

        assertEquals(Set.of("AE_USED"), resolver.getUsedKeys());
        assertEquals(Set.of("AE_UNUSED"), resolver.getUnusedKeys());
    }

    @Test
    void builtinPlaceholdersRemainInUrlPattern() throws IOException {
        JsonNode root = parse("urlPattern: 'https://example.com/${name}/v${version}.zip'\n");

        resolve(root, Map.of(), false);

        assertEquals("https://example.com/${name}/v${version}.zip", root.get("urlPattern").textValue());
    }

    @Test
    void externalValueOverridesBuiltinPlaceholder() throws IOException {
        JsonNode root = parse("urlPattern: 'https://example.com/${name}/v${version}.zip'\n");

        resolve(root, Map.of("name", "external"), false);

        assertEquals("https://example.com/external/v${version}.zip", root.get("urlPattern").textValue());
    }

    @Test
    void builtinPlaceholderOutsideUrlPatternIsMissing() throws IOException {
        JsonNode root = parse("url: 'https://example.com/v${version}.zip'\n");

        PlaceholderResolutionException exception = assertThrows(PlaceholderResolutionException.class,
                () -> resolve(root, Map.of(), false));

        assertTrue(exception.getProblems().get(0).contains("${version}"), exception.getProblems().toString());
    }

    @Test
    void sensitiveCredentialFieldsAreDeferred() throws IOException {
        JsonNode root = parse("""
                urlResolver:
                  url: 'https://example.com/a.zip'
                  username: '${AE_USER}'
                  password: '${AE_PASSWORD}'
                  token: '${AE_TOKEN}'
                  headerName: '${AE_HEADER_NAME}'
                  headerValue: '${AE_HEADER_VALUE}'
                """);

        resolve(root, Map.of("AE_USER", "user", "AE_PASSWORD", "secret", "AE_TOKEN", "token",
                             "AE_HEADER_NAME", "Authorization", "AE_HEADER_VALUE", "Bearer secret"), true);

        JsonNode urlResolver = root.get("urlResolver");
        assertEquals(DeferredPlaceholder.encode("AE_USER"), urlResolver.get("username").textValue());
        assertEquals(DeferredPlaceholder.encode("AE_PASSWORD"), urlResolver.get("password").textValue());
        assertEquals(DeferredPlaceholder.encode("AE_TOKEN"), urlResolver.get("token").textValue());
        assertEquals(DeferredPlaceholder.encode("AE_HEADER_VALUE"), urlResolver.get("headerValue").textValue());
        assertEquals("Authorization", urlResolver.get("headerName").textValue());
        assertEquals(List.of("AE_PASSWORD"), DeferredPlaceholder.keys(urlResolver.get("password").textValue()));
    }

    @Test
    void secretPrefixedKeysAreDeferredInAnyField() throws IOException {
        JsonNode root = parse("organization: '${AE_SECRET_ORG}'\n");

        resolve(root, Map.of("AE_SECRET_ORG", "secret"), true);

        assertEquals(DeferredPlaceholder.encode("AE_SECRET_ORG"), root.get("organization").textValue());
    }

    @Test
    void sensitiveValuesAreInlinedWhenDeferralIsDisabled() throws IOException {
        JsonNode root = parse("""
                urlResolver:
                  password: '${AE_PASSWORD}'
                """);

        resolve(root, Map.of("AE_PASSWORD", "secret"), false);

        assertEquals("secret", root.get("urlResolver").get("password").textValue());
        assertFalse(DeferredPlaceholder.contains(root.get("urlResolver").get("password").textValue()));
    }

    @Test
    void sensitivePlaceholderInStructuralFieldIsRejected() throws IOException {
        JsonNode root = parse("""
                urlResolver:
                  url: '${AE_SECRET_URL}'
                """);

        PlaceholderResolutionException exception = assertThrows(PlaceholderResolutionException.class,
                () -> resolve(root, Map.of("AE_SECRET_URL", "https://example.com/a.zip"), true));

        assertTrue(exception.getProblems().get(0).contains("resolved at generation time"),
                exception.getProblems().toString());
    }

    @Test
    void deferredKeyMustBeAValidEnvironmentVariableName() throws IOException {
        JsonNode root = parse("organization: '${AE_SECRET_MY.KEY}'\n");

        PlaceholderResolutionException exception = assertThrows(PlaceholderResolutionException.class,
                () -> resolve(root, Map.of("AE_SECRET_MY.KEY", "secret"), true));

        assertTrue(exception.getProblems().get(0).contains("environment variable name"),
                exception.getProblems().toString());
    }

    @Test
    void invalidPlaceholderNameIsRejected() throws IOException {
        JsonNode root = parse("value: '${1AE}'\n");

        PlaceholderResolutionException exception = assertThrows(PlaceholderResolutionException.class,
                () -> resolve(root, Map.of(), false));

        assertTrue(exception.getProblems().get(0).contains("invalid placeholder name"),
                exception.getProblems().toString());
    }

    @Test
    void unterminatedPlaceholderIsRejected() throws IOException {
        JsonNode root = parse("value: '${AE_URL'\n");

        PlaceholderResolutionException exception = assertThrows(PlaceholderResolutionException.class,
                () -> resolve(root, Map.of("AE_URL", "https://example.com"), false));

        assertTrue(exception.getProblems().get(0).contains("unterminated placeholder"),
                exception.getProblems().toString());
    }

    @Test
    void reservedMarkerCharacterInConfigurationIsRejected() throws IOException {
        JsonNode root = parse("value: 'a" + DeferredPlaceholder.START + "b'\n");

        PlaceholderResolutionException exception = assertThrows(PlaceholderResolutionException.class,
                () -> resolve(root, Map.of(), false));

        assertTrue(exception.getProblems().get(0).contains("reserved placeholder marker"),
                exception.getProblems().toString());
    }

    @Test
    void multilineValueIsRejected() throws IOException {
        JsonNode root = parse("value: '${AE_VALUE}'\n");

        PlaceholderResolutionException exception = assertThrows(PlaceholderResolutionException.class,
                () -> resolve(root, Map.of("AE_VALUE", "a\nb"), false));

        assertTrue(exception.getProblems().get(0).contains("must be single-line"),
                exception.getProblems().toString());
    }

    @Test
    void invalidProvidedKeyIsRejected() throws IOException {
        JsonNode root = parse("value: 'static'\n");

        PlaceholderResolutionException exception = assertThrows(PlaceholderResolutionException.class,
                () -> resolve(root, Map.of("1AE", "x"), false));

        assertTrue(exception.getProblems().get(0).contains("is not a valid placeholder name"),
                exception.getProblems().toString());
    }

    private static void resolve(JsonNode root, Map<String, String> values, boolean deferSensitive) {
        new PipelinePlaceholderResolver(values, deferSensitive).resolve(root);
    }

    private static JsonNode parse(String yaml) throws IOException {
        return MAPPER.readTree(yaml);
    }
}
