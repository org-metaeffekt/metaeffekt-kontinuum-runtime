package org.metaeffekt.kontinuum.runtime.testcases;

import org.junit.jupiter.api.Test;
import org.metaeffekt.kontinuum.runtime.models.shared.Stage;
import org.metaeffekt.kontinuum.runtime.testcases.GeneratedPipeline.PipelineStep;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.metaeffekt.kontinuum.runtime.models.shared.Processors.ENRICH_WITH_REFERENCE;
import static org.metaeffekt.kontinuum.runtime.models.shared.Processors.INVENTORY_TO_CYCLONEDX;

/**
 * Test case 0011 (configuration 01): CycloneDX generation is enabled for two assets. Asset a uses the default inventory
 * name, asset b a configured one. Each asset must get an {@code inventory-to-cyclonedx} conversion in the prepare stage
 * (after the enrichment of the inventory) and one in the summarize stage. The conversions are checked in the local
 * and in the GitLab pipeline. Nothing is executed.
 */
class TestCase0011Config01Test extends AbstractTestCase {

    private static final String ORGANIZATION = "Test Organization";
    private static final String ORGANIZATION_URL = "https://example.com";

    @Test
    void localPipeline_convertsInventoryToCycloneDxInPrepareStage() throws IOException {
        GeneratedPipeline pipeline = generateLocalPipeline();

        assertPrepareConversion(pipeline, "a", "Application A", "a-inventory.xlsx");
        assertPrepareConversion(pipeline, "b", "Application B", "my-b-inventory.xlsx");
    }

    @Test
    void localPipeline_convertsInventoryToCycloneDxInSummarizeStage() throws IOException {
        GeneratedPipeline pipeline = generateLocalPipeline();

        assertSummarizeConversion(pipeline, "a", "Application A", "a-inventory.xlsx");
        assertSummarizeConversion(pipeline, "b", "Application B", "my-b-inventory.xlsx");
    }

    @Test
    void localPipeline_convertsOnlyOncePerAssetAndStage() throws IOException {
        GeneratedPipeline pipeline = generateLocalPipeline();

        // step() fails unless there is exactly one step per stage and asset
        for (String assetId : List.of("a", "b")) {
            pipeline.step(Stage.PREPARE, INVENTORY_TO_CYCLONEDX, assetId);
            pipeline.step(Stage.SUMMARIZE, INVENTORY_TO_CYCLONEDX, assetId);
        }
        assertEquals(4, cycloneDxInvocations(pipeline).size(), pipeline.toString());
    }

    @Test
    void localPipeline_convertsAfterTheInventoryIsEnriched() throws IOException {
        GeneratedPipeline pipeline = generateLocalPipeline();
        String script = pipeline.toString();

        for (String assetId : List.of("a", "b")) {
            int enrichment = script.indexOf(
                    "# --- PREPARE: " + ENRICH_WITH_REFERENCE.getId() + " (" + assetId + ") ----");
            int conversion = script.indexOf(
                    "# --- PREPARE: " + INVENTORY_TO_CYCLONEDX.getId() + " (" + assetId + ") ----");
            assertTrue(enrichment >= 0, script);
            assertTrue(conversion > enrichment, "CycloneDX conversion of " + assetId + " must follow the enrichment:\n" + script);
        }
    }

    @Test
    void gitlabPipeline_passesCycloneDxParameters() throws IOException {
        GeneratedPipeline pipeline = generateGitlabPipeline();

        List<List<String>> invocations = cycloneDxInvocations(pipeline);
        assertEquals(4, invocations.size(), pipeline.toString());

        for (String assetName : List.of("Application A", "Application B")) {
            List<List<String>> ofAsset = invocations.stream()
                    .filter(lines -> lines.contains("-Dparam.document.name='" + assetName + "'"))
                    .toList();
            assertEquals(2, ofAsset.size(), "Expected a conversion in prepare and summarize for " + assetName);

            for (List<String> lines : ofAsset) {
                assertTrue(lines.contains("-Dparam.document.organization='" + ORGANIZATION + "'"), lines.toString());
                assertTrue(lines.contains("-Dparam.document.organization.url='" + ORGANIZATION_URL + "'"), lines.toString());
                assertTrue(lines.contains("-Dparam.document.output.format='JSON'"), lines.toString());
            }
        }

        assertGitlabOutput(invocations, stageFile(Stage.PREPARE, "a", "a-cyclonedx.json"));
        assertGitlabOutput(invocations, stageFile(Stage.PREPARE, "b", "b-cyclonedx.json"));
        assertGitlabOutput(invocations, stageFile(Stage.SUMMARIZE, "a", "a-cyclonedx.json"));
        assertGitlabOutput(invocations, stageFile(Stage.SUMMARIZE, "b", "b-cyclonedx.json"));
    }

    /**
     * The prepare stage converts the inventory it has just written, so the input of the conversion is the output of
     * the enrichment.
     */
    private void assertPrepareConversion(GeneratedPipeline pipeline, String assetId, String assetName, String inventoryName) {
        Path preparedInventory = stageFile(Stage.PREPARE, assetId, inventoryName);

        PipelineStep step = pipeline.step(Stage.PREPARE, INVENTORY_TO_CYCLONEDX, assetId);
        assertConversion(step, assetName, preparedInventory, stageFile(Stage.PREPARE, assetId, assetId + "-cyclonedx.json"));
        pipeline.step(Stage.PREPARE, ENRICH_WITH_REFERENCE, assetId)
                .assertParameter("output.inventory.file", preparedInventory);
    }

    /**
     * Without scan and advise steps the summarize stage still sees the prepared inventory.
     */
    private void assertSummarizeConversion(GeneratedPipeline pipeline, String assetId, String assetName, String inventoryName) {
        PipelineStep step = pipeline.step(Stage.SUMMARIZE, INVENTORY_TO_CYCLONEDX, assetId);
        assertConversion(step, assetName, stageFile(Stage.PREPARE, assetId, inventoryName),
                stageFile(Stage.SUMMARIZE, assetId, assetId + "-cyclonedx.json"));
    }

    private static void assertConversion(PipelineStep step, String assetName, Path inputInventory, Path outputBom) {
        step.assertContains(INVENTORY_TO_CYCLONEDX.getPath());
        step.assertParameter("input.inventory.file", inputInventory);
        step.assertParameter("output.bom.file", outputBom);
        step.assertParameter("param.document.name", assetName);
        step.assertParameter("param.document.organization", ORGANIZATION);
        step.assertParameter("param.document.organization.url", ORGANIZATION_URL);
        step.assertParameter("param.document.output.format", "JSON");
    }

    private static void assertGitlabOutput(List<List<String>> invocations, Path outputBom) {
        assertTrue(invocations.stream().anyMatch(lines -> lines.contains("-Doutput.bom.file='" + outputBom + "'")),
                "No CycloneDX conversion writes " + outputBom + ":\n" + invocations);
    }

    private static List<List<String>> cycloneDxInvocations(GeneratedPipeline pipeline) {
        return pipeline.mavenInvocations().stream()
                .filter(lines -> lines.get(0).contains(INVENTORY_TO_CYCLONEDX.getPath())).toList();
    }
}
