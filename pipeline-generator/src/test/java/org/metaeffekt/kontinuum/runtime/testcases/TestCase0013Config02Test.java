package org.metaeffekt.kontinuum.runtime.testcases;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.metaeffekt.kontinuum.runtime.models.shared.Stage;
import org.metaeffekt.kontinuum.runtime.testcases.GeneratedPipeline.PipelineStep;

import java.io.IOException;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.metaeffekt.kontinuum.runtime.models.shared.Processors.ATTACH_METADATA;
import static org.metaeffekt.kontinuum.runtime.models.shared.Processors.CYCLONEDX_TO_INVENTORY;
import static org.metaeffekt.kontinuum.runtime.models.shared.Processors.DOWNLOAD_ASSET;
import static org.metaeffekt.kontinuum.runtime.models.shared.Processors.SCAN_DIRECTORY;

/**
 * Test case 0013 (configuration 02): the CycloneDX document has an empty components array. The conversion must still
 * create the inventory of an asset of type {@code cyclonedx}.
 */
class TestCase0013Config02Test extends AbstractTestCase {

    private static final String BOM = "empty-components-bom.cdx.json";

    @Test
    void localPipeline_convertsCycloneDxDocumentWithoutComponentsToInventory() throws IOException {
        GeneratedPipeline pipeline = generateLocalPipeline();

        pipeline.step(Stage.FETCH, DOWNLOAD_ASSET, "sbom")
                .assertParameter("param.asset.url", "file:" + getTestCaseWorkbenchDir().resolve("boms/" + BOM));

        PipelineStep extraction = pipeline.step(Stage.EXTRACT, CYCLONEDX_TO_INVENTORY, "sbom");
        extraction.assertContains(CYCLONEDX_TO_INVENTORY.getPath());
        extraction.assertParameter("input.bom.file", stageFile(Stage.FETCH, "sbom", BOM));
        extraction.assertParameter("output.inventory.file", stageFile(Stage.EXTRACT, "sbom", "sbom-inventory.xlsx"));

        // the converted inventory is the input of the following stage, and no directory scan runs
        pipeline.step(Stage.PREPARE, ATTACH_METADATA, "sbom")
                .assertParameter("input.inventory.file", stageFile(Stage.EXTRACT, "sbom", "sbom-inventory.xlsx"));
        pipeline.assertNoStep(Stage.EXTRACT, SCAN_DIRECTORY, "sbom");
    }

    @Test
    void gitlabPipeline_convertsCycloneDxDocumentWithoutComponentsToInventory() throws IOException {
        PipelineStep conversion = generateGitlabPipeline().mavenInvocation(CYCLONEDX_TO_INVENTORY);
        conversion.assertParameter("input.bom.file", stageFile(Stage.FETCH, "sbom", BOM));
        conversion.assertParameter("output.inventory.file", stageFile(Stage.EXTRACT, "sbom", "sbom-inventory.xlsx"));
    }

    @Test
    @Tag(SYSTEM)
    void execution_convertsCycloneDxDocumentWithoutComponentsToInventory() throws Exception {
        runLocalPipeline();

        Path inventory = stageFile(Stage.EXTRACT, "sbom", "sbom-inventory.xlsx");
        assertTrue(readArtifacts(inventory).isEmpty(), "Inventory expected to have no artifacts: " + inventory);
    }
}
