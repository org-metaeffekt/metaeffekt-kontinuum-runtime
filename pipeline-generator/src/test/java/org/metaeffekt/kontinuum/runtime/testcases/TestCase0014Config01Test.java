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

/**
 * Test case 0014 (configuration 01): the inventory of an asset of type {@code spdx} is created by converting the
 * fetched SPDX document.
 */
class TestCase0014Config01Test extends AbstractTestCase {

    private static final String ASSET = "sbom";
    private static final String BOM = "sample.spdx.json";
    private static final String INVENTORY = "sbom-inventory.xlsx";
    private static final String POM = "convert/convert_spdx-to-inventory.xml";

    @Test
    void localPipeline_convertsSpdxDocument() throws IOException {
        GeneratedPipeline pipeline = generateLocalPipeline();

        pipeline.step(Stage.FETCH, "download-asset", ASSET)
                .assertParameter("param.asset.url", "file:" + getTestCaseWorkbenchDir().resolve("boms/" + BOM));

        PipelineStep conversion = pipeline.step(Stage.EXTRACT, "spdx-to-inventory", ASSET);
        conversion.assertContains(POM);
        conversion.assertParameter("input.bom.file", stageFile(Stage.FETCH, ASSET, BOM));
        conversion.assertParameter("output.inventory.file", stageFile(Stage.EXTRACT, ASSET, INVENTORY));

        pipeline.step(Stage.PREPARE, "attach-metadata", ASSET)
                .assertParameter("input.inventory.file", stageFile(Stage.EXTRACT, ASSET, INVENTORY));
        assertThrows(AssertionError.class, () -> pipeline.step(Stage.EXTRACT, "scan-directory", ASSET));
    }

    @Test
    void gitlabPipeline_convertsSpdxDocument() throws IOException {
        GeneratedPipeline pipeline = generateGitlabPipeline();

        List<List<String>> invocations = pipeline.mavenInvocations().stream()
                .filter(lines -> lines.get(0).contains(POM)).toList();
        assertEquals(1, invocations.size(), pipeline.toString());
        List<String> lines = invocations.get(0);
        assertTrue(lines.contains("-Dinput.bom.file='" + stageFile(Stage.FETCH, ASSET, BOM) + "'"), lines.toString());
        assertTrue(lines.contains("-Doutput.inventory.file='" + stageFile(Stage.EXTRACT, ASSET, INVENTORY) + "'"),
                lines.toString());
    }

    @Test
    @Tag(ROUNDTRIP)
    void execution_convertsSpdxDocument() throws Exception {
        runLocalPipeline();

        Path inventory = stageFile(Stage.EXTRACT, ASSET, INVENTORY);
        assertFileExists(inventory);

        List<Artifact> artifacts = new InventoryReader().readInventory(inventory.toFile()).getArtifacts();
        assertEquals(4, artifacts.size(), artifacts.toString());

        Artifact log4j = artifacts.stream()
                .filter(artifact -> "log4j-core".equals(artifact.getId()))
                .findFirst()
                .orElseThrow(() -> new AssertionError("log4j-core expected: " + artifacts));
        assertEquals("2.14.1", log4j.getVersion());
        assertEquals("pkg:maven/org.apache.logging.log4j/log4j-core@2.14.1", log4j.get(Artifact.Attribute.PURL));
    }
}
