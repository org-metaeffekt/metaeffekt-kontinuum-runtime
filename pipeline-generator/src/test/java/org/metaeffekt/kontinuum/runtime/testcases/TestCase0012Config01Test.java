package org.metaeffekt.kontinuum.runtime.testcases;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.metaeffekt.kontinuum.runtime.models.shared.Stage;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static java.nio.file.Files.size;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Test case 0012 (configuration 01): SPDX and CycloneDX documents for two assets. The inventory of asset a has its
 * headers but no content, the inventory of asset b has content. The documents must be created in the prepare and in the
 * summarize stage for both assets, and those of asset b must contain the artifacts of its inventory.
 */
class TestCase0012Config01Test extends AbstractTestCase {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    // an artifact of the inventory of asset b (file name and component name)
    private static final String ARTIFACT_FILE = "curvesapi-1.08.jar";
    private static final String ARTIFACT_COMPONENT = "curvesapi";

    @Test
    @Tag(ROUNDTRIP)
    void execution_convertsEmptyInventoryToSpdxAndCycloneDx() throws Exception {
        runLocalPipeline();

        for (Stage stage : List.of(Stage.PREPARE, Stage.SUMMARIZE)) {
            for (String bom : List.of("a-spdx.json", "a-cyclonedx.json")) {
                Path file = stageFile(stage, "a", bom);
                assertFileExists(file);
                assertTrue(size(file) > 0, "BOM expected to be not empty: " + file);
                // an empty inventory must still result in a valid document
                String content = Files.readString(file);
                assertDoesNotThrow(() -> MAPPER.readTree(content), "Invalid JSON: " + file);
            }
        }
    }

    @Test
    @Tag(ROUNDTRIP)
    void execution_convertsInventoryWithContentToSpdx() throws Exception {
        runLocalPipeline();

        for (Stage stage : List.of(Stage.PREPARE, Stage.SUMMARIZE)) {
            JsonNode spdx = readJson(stageFile(stage, "b", "b-spdx.json"));
            assertTrue(containsName(spdx.path("packages"), ARTIFACT_FILE), "SPDX package missing in " + stage);
        }
    }

    @Test
    @Tag(ROUNDTRIP)
    void execution_convertsInventoryWithContentToCycloneDx() throws Exception {
        runLocalPipeline();

        for (Stage stage : List.of(Stage.PREPARE, Stage.SUMMARIZE)) {
            JsonNode cyclonedx = readJson(stageFile(stage, "b", "b-cyclonedx.json"));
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
