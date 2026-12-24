package org.metaeffekt.kontinuum.runtime.testcases;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.metaeffekt.core.inventory.processor.reader.InventoryReader;
import org.metaeffekt.kontinuum.runtime.models.shared.Stage;
import org.metaeffekt.kontinuum.runtime.testcases.GeneratedPipeline.PipelineStep;

import java.io.IOException;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;
import static org.metaeffekt.kontinuum.runtime.models.shared.DefaultProcessorCatalog.ProcessorIds.ATTACH_METADATA;
import static org.metaeffekt.kontinuum.runtime.models.shared.DefaultProcessorCatalog.ProcessorIds.CYCLONEDX_TO_INVENTORY;
import static org.metaeffekt.kontinuum.runtime.models.shared.DefaultProcessorCatalog.ProcessorIds.DOWNLOAD_ASSET;
import static org.metaeffekt.kontinuum.runtime.models.shared.DefaultProcessorCatalog.ProcessorIds.SCAN_DIRECTORY;
import static org.metaeffekt.kontinuum.runtime.models.shared.ProcessorParameterKey.INPUT_BOM_FILE;
import static org.metaeffekt.kontinuum.runtime.models.shared.ProcessorParameterKey.INPUT_INVENTORY_FILE;
import static org.metaeffekt.kontinuum.runtime.models.shared.ProcessorParameterKey.OUTPUT_INVENTORY_FILE;
import static org.metaeffekt.kontinuum.runtime.models.shared.ProcessorParameterKey.PARAM_ASSET_URL;

/**
 * Test case 0013 (configuration 02): the CycloneDX document has an empty components array. The conversion must still
 * create the inventory of an asset of type {@code cyclonedx}.
 */
class TestCase0013Config02Test extends AbstractTestCase {

    private static final String POM = "convert/convert_cyclonedx-to-inventory.xml";
    private static final String BOM = "empty-components-bom.cdx.json";

    @Test
    void localPipeline_convertsCycloneDxDocumentWithoutComponentsToInventory() throws IOException {
        GeneratedPipeline pipeline = generateLocalPipeline();

        pipeline.step(Stage.FETCH, DOWNLOAD_ASSET, "sbom")
                .assertParameter(PARAM_ASSET_URL, "file:" + getTestCaseWorkbenchDir().resolve("boms/" + BOM));

        PipelineStep extraction = pipeline.step(Stage.EXTRACT, CYCLONEDX_TO_INVENTORY, "sbom");
        extraction.assertContains(POM);
        extraction.assertParameter(INPUT_BOM_FILE, stageFile(Stage.FETCH, "sbom", BOM));
        extraction.assertParameter(OUTPUT_INVENTORY_FILE, stageFile(Stage.EXTRACT, "sbom", "sbom-inventory.xlsx"));

        // the converted inventory is the input of the following stage, and no directory scan runs
        pipeline.step(Stage.PREPARE, ATTACH_METADATA, "sbom")
                .assertParameter(INPUT_INVENTORY_FILE, stageFile(Stage.EXTRACT, "sbom", "sbom-inventory.xlsx"));
        assertThrows(AssertionError.class, () -> pipeline.step(Stage.EXTRACT, SCAN_DIRECTORY, "sbom"));
    }

    @Test
    void gitlabPipeline_convertsCycloneDxDocumentWithoutComponentsToInventory() throws IOException {
        GeneratedPipeline pipeline = generateGitlabPipeline();

        PipelineStep invocation = pipeline.mavenInvocation(POM);
        invocation.assertParameter(INPUT_BOM_FILE, stageFile(Stage.FETCH, "sbom", BOM));
        invocation.assertParameter(OUTPUT_INVENTORY_FILE, stageFile(Stage.EXTRACT, "sbom", "sbom-inventory.xlsx"));
    }

    @Test
    @Tag(SYSTEM)
    void execution_convertsCycloneDxDocumentWithoutComponentsToInventory() throws Exception {
        runLocalPipeline();

        Path inventory = stageFile(Stage.EXTRACT, "sbom", "sbom-inventory.xlsx");
        assertFileExists(inventory);
        assertTrue(new InventoryReader().readInventory(inventory.toFile()).getArtifacts().isEmpty(),
                "Inventory expected to have no artifacts: " + inventory);
    }
}