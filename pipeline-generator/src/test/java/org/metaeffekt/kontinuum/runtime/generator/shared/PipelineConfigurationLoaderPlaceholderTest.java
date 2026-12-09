package org.metaeffekt.kontinuum.runtime.generator.shared;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.metaeffekt.kontinuum.runtime.models.shared.PipelineConfiguration;
import org.metaeffekt.kontinuum.runtime.models.shared.PipelineConfiguration.ProjectProperties.Asset;
import org.metaeffekt.kontinuum.runtime.placeholder.DeferredPlaceholder;
import org.metaeffekt.kontinuum.runtime.placeholder.PlaceholderResolutionException;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PipelineConfigurationLoaderPlaceholderTest {

    private static final String CONFIG = """
            projectProperties:
              project:
                id: "placeholder-project"
                name: "Placeholder Project"
                version: "1.0.0"
              assets:
                - id: "asset"
                  name: "asset"
                  version: "1.0.0"
                  reference: "inventories/reference-inventory/inventory"
                  urlResolver:
                    url: "${AE_ASSET_URL}"
                    username: "${AE_SECRET_USER}"
            """;

    private static final String CONFIG_WITHOUT_PLACEHOLDERS = """
            projectProperties:
              project:
                id: "static-project"
              assets:
                - id: "asset"
                  reference: "inventories/reference-inventory/inventory"
                  urlResolver:
                    url: "https://example.com/a.zip"
            """;

    private static final String CONFIG_WITH_URL_PATTERN = """
            projectProperties:
              project:
                id: "pattern-project"
              assets:
                - id: "asset"
                  name: "asset"
                  version: "1.0.0"
                  reference: "inventories/reference-inventory/inventory"
                  urlResolver:
                    urlPattern: "https://example.com/${name}/v${version}.zip"
            """;

    @TempDir
    Path tempDir;

    @Test
    void resolvesPlaceholdersBeforeValidation() throws IOException {
        PipelineConfiguration configuration = new PipelineConfigurationLoader().readConfig(
                write(CONFIG), Map.of("AE_ASSET_URL", "https://example.com/a.zip", "AE_SECRET_USER", "user"), true);

        Asset asset = configuration.getProjectProperties().getAssets().get(0);
        assertEquals("https://example.com/a.zip", asset.getUrlResolver().getUrl());
    }

    @Test
    void defersSensitivePlaceholders() throws IOException {
        PipelineConfiguration configuration = new PipelineConfigurationLoader().readConfig(
                write(CONFIG), Map.of("AE_ASSET_URL", "https://example.com/a.zip", "AE_SECRET_USER", "user"), true);

        Asset asset = configuration.getProjectProperties().getAssets().get(0);
        assertEquals(DeferredPlaceholder.encode("AE_SECRET_USER"), asset.getUrlResolver().getUsername());
    }

    @Test
    void inlinesSensitivePlaceholdersWhenDeferralIsDisabled() throws IOException {
        PipelineConfiguration configuration = new PipelineConfigurationLoader().readConfig(
                write(CONFIG), Map.of("AE_ASSET_URL", "https://example.com/a.zip", "AE_SECRET_USER", "user"), false);

        Asset asset = configuration.getProjectProperties().getAssets().get(0);
        assertEquals("user", asset.getUrlResolver().getUsername());
    }

    @Test
    void missingPlaceholderTerminatesGeneration() throws IOException {
        PlaceholderResolutionException exception = assertThrows(PlaceholderResolutionException.class,
                () -> new PipelineConfigurationLoader().readConfig(write(CONFIG), Map.of(), true));

        assertTrue(exception.getProblems().stream().anyMatch(problem -> problem.contains("${AE_ASSET_URL}")
                                                                              && problem.contains("url")),
                exception.getProblems().toString());
    }

    @Test
    void builtinUrlPatternPlaceholdersKeepWorking() throws IOException {
        PipelineConfiguration configuration = new PipelineConfigurationLoader().readConfig(
                write(CONFIG_WITH_URL_PATTERN));

        Asset asset = configuration.getProjectProperties().getAssets().get(0);
        assertEquals("https://example.com/asset/v1.0.0.zip", asset.getUrlResolver().getUrl());
    }

    @Test
    void configurationWithoutPlaceholdersStillLoads() throws IOException {
        PipelineConfiguration configuration = new PipelineConfigurationLoader().readConfig(
                write(CONFIG_WITHOUT_PLACEHOLDERS));

        assertEquals("static-project", configuration.getProjectProperties().getProject().getId());
    }

    private File write(String content) throws IOException {
        Path file = tempDir.resolve("pipeline-config.yaml");
        Files.writeString(file, content, StandardCharsets.UTF_8);
        return file.toFile();
    }
}
