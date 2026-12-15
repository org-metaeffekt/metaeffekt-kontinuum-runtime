package org.metaeffekt.kontinuum.runtime.testcases;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.metaeffekt.core.inventory.processor.model.Artifact;
import org.metaeffekt.core.inventory.processor.reader.InventoryReader;
import org.metaeffekt.kontinuum.runtime.models.shared.Stage;
import org.metaeffekt.kontinuum.runtime.testcases.GeneratedPipeline.PipelineStep;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.metaeffekt.kontinuum.runtime.models.shared.Processors.ATTACH_METADATA;
import static org.metaeffekt.kontinuum.runtime.models.shared.Processors.CYCLONEDX_TO_INVENTORY;
import static org.metaeffekt.kontinuum.runtime.models.shared.Processors.DOWNLOAD_ASSET;
import static org.metaeffekt.kontinuum.runtime.models.shared.Processors.SCAN_DIRECTORY;

/**
 * Test case 0013 (configuration 01): the inventory of an asset of type {@code cyclonedx} is created by converting the
 * fetched CycloneDX document.
 */
class TestCase0013Config01Test extends AbstractTestCase {

    private static final String BOM = "complex-sample-bom.cdx.json";

    @Test
    void localPipeline_convertsCycloneDxDocumentToInventory() throws IOException {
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
        assertThrows(AssertionError.class, () -> pipeline.step(Stage.EXTRACT, SCAN_DIRECTORY, "sbom"));
    }

    @Test
    void gitlabPipeline_convertsCycloneDxDocumentToInventory() throws IOException {
        GeneratedPipeline pipeline = generateGitlabPipeline();

        List<List<String>> invocations = pipeline.mavenInvocations().stream()
                .filter(lines -> lines.get(0).contains(CYCLONEDX_TO_INVENTORY.getPath())).toList();
        assertEquals(1, invocations.size(), pipeline.toString());
        List<String> lines = invocations.get(0);
        assertTrue(lines.contains("-Dinput.bom.file='" + stageFile(Stage.FETCH, "sbom", BOM) + "'"), lines.toString());
        assertTrue(lines.contains("-Doutput.inventory.file='"
                + stageFile(Stage.EXTRACT, "sbom", "sbom-inventory.xlsx") + "'"), lines.toString());
    }

    @Test
    @Tag(SYSTEM)
    void execution_convertsCycloneDxDocumentToInventory() throws Exception {
        runLocalPipeline();

        Path inventory = stageFile(Stage.EXTRACT, "sbom", "sbom-inventory.xlsx");
        assertFileExists(inventory);

        // seven components of the document and the one nested in acme-internal-crypto
        List<Artifact> artifacts = new InventoryReader().readInventory(inventory.toFile()).getArtifacts();
        assertEquals(8, artifacts.size(), artifacts.toString());

        Artifact log4j = artifacts.stream()
                .filter(artifact -> "log4j-core-2.14.1".equals(artifact.getId()))
                .findFirst()
                .orElseThrow(() -> new AssertionError("log4j-core 2.14.1 expected: " + artifacts));
        assertEquals("log4j-core", log4j.getComponent());
        assertEquals("2.14.1", log4j.getVersion());
    }
}
