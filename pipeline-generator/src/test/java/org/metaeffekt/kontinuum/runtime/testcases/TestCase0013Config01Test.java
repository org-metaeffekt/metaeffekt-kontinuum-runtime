package org.metaeffekt.kontinuum.runtime.testcases;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.metaeffekt.core.inventory.processor.model.Artifact;
import org.metaeffekt.kontinuum.runtime.models.shared.Stage;
import org.metaeffekt.kontinuum.runtime.testcases.GeneratedPipeline.PipelineStep;

import java.io.IOException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
        pipeline.assertNoStep(Stage.EXTRACT, SCAN_DIRECTORY, "sbom");
    }

    @Test
    void gitlabPipeline_convertsCycloneDxDocumentToInventory() throws IOException {
        PipelineStep conversion = generateGitlabPipeline().mavenInvocation(CYCLONEDX_TO_INVENTORY);
        conversion.assertParameter("input.bom.file", stageFile(Stage.FETCH, "sbom", BOM));
        conversion.assertParameter("output.inventory.file", stageFile(Stage.EXTRACT, "sbom", "sbom-inventory.xlsx"));
    }

    @Test
    @Tag(SYSTEM)
    void execution_convertsCycloneDxDocumentToInventory() throws Exception {
        runLocalPipeline();

        // seven components of the document and the one nested in acme-internal-crypto
        List<Artifact> artifacts = readArtifacts(stageFile(Stage.EXTRACT, "sbom", "sbom-inventory.xlsx"));
        assertEquals(8, artifacts.size(), artifacts.toString());

        Artifact log4j = artifacts.stream()
                .filter(artifact -> "log4j-core-2.14.1".equals(artifact.getId()))
                .findFirst()
                .orElseThrow(() -> new AssertionError("log4j-core 2.14.1 expected: " + artifacts));
        assertEquals("log4j-core", log4j.getComponent());
        assertEquals("2.14.1", log4j.getVersion());
    }
}
