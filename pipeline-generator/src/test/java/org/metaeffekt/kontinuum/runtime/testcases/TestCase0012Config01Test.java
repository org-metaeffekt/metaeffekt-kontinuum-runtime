package org.metaeffekt.kontinuum.runtime.testcases;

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
 * Test case 0012 (configuration 01): the configured inventory file exists and has its headers, but no content. The
 * SPDX and CycloneDX documents must still be created in the prepare and in the summarize stage.
 */
class TestCase0012Config01Test extends AbstractTestCase {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    @Test
    @Tag(ROUNDTRIP)
    void execution_convertsEmptyInventoryToSpdxAndCycloneDx() throws Exception {
        runLocalPipeline();

        for (Stage stage : List.of(Stage.PREPARE, Stage.SUMMARIZE)) {
            for (String bom : List.of("a-spdx.json", "a-cyclonedx.json")) {
                Path file = stageFile(stage, "a", bom);
                assertFileExists(file);
                assertTrue(size(file) > 0, "BOM expected to be not empty: " + file);
                // valid document without the artifacts of an inventory with content (see test case 0014)
                String content = Files.readString(file);
                assertDoesNotThrow(() -> MAPPER.readTree(content), "Invalid JSON: " + file);
            }
        }
    }
}
