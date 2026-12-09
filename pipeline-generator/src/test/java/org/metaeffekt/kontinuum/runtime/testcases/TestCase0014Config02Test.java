package org.metaeffekt.kontinuum.runtime.testcases;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.metaeffekt.core.inventory.processor.reader.InventoryReader;
import org.metaeffekt.kontinuum.runtime.models.shared.Stage;

import java.io.IOException;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Test case 0014 (configuration 02): the SPDX document has an empty packages array. The conversion must still create
 * the inventory of an asset of type {@code spdx}.
 */
class TestCase0014Config02Test extends AbstractTestCase {

    private static final String ASSET = "sbom";
    private static final String BOM = "empty-packages.spdx.json";
    private static final String INVENTORY = "sbom-inventory.xlsx";

    @Test
    void localPipeline_convertsEmptyDocument() throws IOException {
        GeneratedPipeline pipeline = generateLocalPipeline();

        pipeline.step(Stage.EXTRACT, "spdx-to-inventory", ASSET)
                .assertParameter("input.bom.file", stageFile(Stage.FETCH, ASSET, BOM));
    }

    @Test
    @Tag(ROUNDTRIP)
    void execution_createsEmptyInventory() throws Exception {
        runLocalPipeline();

        Path inventory = stageFile(Stage.EXTRACT, ASSET, INVENTORY);
        assertFileExists(inventory);
        assertTrue(new InventoryReader().readInventory(inventory.toFile()).getArtifacts().isEmpty(),
                "Inventory expected to have no artifacts: " + inventory);
    }
}
