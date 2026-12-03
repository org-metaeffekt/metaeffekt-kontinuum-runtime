package org.metaeffekt.kontinuum.runtime.testcases;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.metaeffekt.kontinuum.runtime.models.shared.Stage;

import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Test case 0014 (configuration 01): the configured inventory has content. The SPDX and CycloneDX documents must be
 * created in the prepare and in the summarize stage and must contain the artifacts of the inventory.
 */
class TestCase0014Config01Test extends AbstractTestCase {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    // an artifact of the input inventory (file name and component name)
    private static final String ARTIFACT_FILE = "curvesapi-1.08.jar";
    private static final String ARTIFACT_COMPONENT = "curvesapi";

    @Test
    @Tag(ROUNDTRIP)
    void execution_convertsInventoryWithContentToSpdx() throws Exception {
        runLocalPipeline();

        for (Stage stage : List.of(Stage.PREPARE, Stage.SUMMARIZE)) {
            JsonNode spdx = readJson(stageFile(stage, "a", "a-spdx.json"));
            assertTrue(containsName(spdx.path("packages"), ARTIFACT_FILE), "SPDX package missing in " + stage);
        }
    }

    @Test
    @Tag(ROUNDTRIP)
    void execution_convertsInventoryWithContentToCycloneDx() throws Exception {
        runLocalPipeline();

        for (Stage stage : List.of(Stage.PREPARE, Stage.SUMMARIZE)) {
            JsonNode cyclonedx = readJson(stageFile(stage, "a", "a-cyclonedx.json"));
            assertTrue(containsName(cyclonedx.path("components"), ARTIFACT_COMPONENT),
                    "CycloneDX component missing in " + stage);
        }
    }

    private static boolean containsName(JsonNode entries, String name) {
        for (JsonNode entry : entries) {
            // CycloneDX nests the components of a component
            if (name.equals(entry.path("name").asText()) || containsName(entry.path("components"), name)) {
                return true;
            }
        }
        return false;
    }

    private static JsonNode readJson(Path file) throws Exception {
        assertFileExists(file);
        return MAPPER.readTree(file.toFile());
    }
}
