package org.metaeffekt.kontinuum.runtime.testcases;

import org.junit.jupiter.api.Test;
import org.metaeffekt.kontinuum.runtime.models.shared.Stage;
import org.metaeffekt.kontinuum.runtime.testcases.GeneratedPipeline.PipelineStep;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.metaeffekt.kontinuum.runtime.models.shared.DefaultProcessorCatalog.ProcessorIds.ENRICH_WITH_REFERENCE;
import static org.metaeffekt.kontinuum.runtime.models.shared.DefaultProcessorCatalog.ProcessorIds.INVENTORY_TO_CYCLONEDX;
import static org.metaeffekt.kontinuum.runtime.models.shared.ProcessorParameterKey.INPUT_INVENTORY_FILE;
import static org.metaeffekt.kontinuum.runtime.models.shared.ProcessorParameterKey.OUTPUT_BOM_FILE;
import static org.metaeffekt.kontinuum.runtime.models.shared.ProcessorParameterKey.OUTPUT_INVENTORY_FILE;
import static org.metaeffekt.kontinuum.runtime.models.shared.ProcessorParameterKey.PARAM_DOCUMENT_NAME;
import static org.metaeffekt.kontinuum.runtime.models.shared.ProcessorParameterKey.PARAM_DOCUMENT_ORGANIZATION;
import static org.metaeffekt.kontinuum.runtime.models.shared.ProcessorParameterKey.PARAM_DOCUMENT_ORGANIZATION_URL;
import static org.metaeffekt.kontinuum.runtime.models.shared.ProcessorParameterKey.PARAM_DOCUMENT_OUTPUT_FORMAT;

/**
 * Test case 0011 (configuration 01): CycloneDX generation is enabled for two assets. Asset a uses the default inventory
 * name, asset b a configured one. Each asset must get an {@code inventory-to-cyclonedx} conversion in the prepare stage
 * (after the enrichment of the inventory) and one in the summarize stage. The conversions are checked in the local
 * and in the GitLab pipeline. Nothing is executed.
 */
class TestCase0011Config01Test extends AbstractTestCase {
    private static final String CYCLONEDX_POM = "convert/convert_inventory-to-cyclonedx.xml";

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
        assertEquals(4, pipeline.findMavenInvocationsOfPom(CYCLONEDX_POM).size(), pipeline.toString());
    }

    @Test
    void localPipeline_convertsAfterTheInventoryIsEnriched() throws IOException {
        GeneratedPipeline pipeline = generateLocalPipeline();
        for (String assetId : List.of("a", "b")) {
            pipeline.assertRunsBefore(Stage.PREPARE, ENRICH_WITH_REFERENCE, INVENTORY_TO_CYCLONEDX, assetId);
        }
    }

    @Test
    void gitlabPipeline_passesCycloneDxParameters() throws IOException {
        GeneratedPipeline pipeline = generateGitlabPipeline();

        List<PipelineStep> invocations = pipeline.findMavenInvocationsOfPom(CYCLONEDX_POM);
        assertEquals(4, invocations.size(), pipeline.toString());

        for (String assetName : List.of("Application A", "Application B")) {
            List<PipelineStep> ofAsset = invocations.stream()
                    .filter(invocation -> invocation.hasProperty(PARAM_DOCUMENT_NAME, assetName))
                    .toList();
            assertEquals(2, ofAsset.size(), "Expected a conversion in prepare and summarize for " + assetName);

            for (PipelineStep invocation : ofAsset) {
                invocation.assertParameter(PARAM_DOCUMENT_ORGANIZATION, ORGANIZATION);
                invocation.assertParameter(PARAM_DOCUMENT_ORGANIZATION_URL, ORGANIZATION_URL);
                invocation.assertParameter(PARAM_DOCUMENT_OUTPUT_FORMAT, "JSON");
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
        pipeline.step(Stage.PREPARE, ENRICH_WITH_REFERENCE, assetId).assertParameter(OUTPUT_INVENTORY_FILE, preparedInventory);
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
        step.assertContains(CYCLONEDX_POM);
        step.assertParameter(INPUT_INVENTORY_FILE, inputInventory);
        step.assertParameter(OUTPUT_BOM_FILE, outputBom);
        step.assertParameter(PARAM_DOCUMENT_NAME, assetName);
        step.assertParameter(PARAM_DOCUMENT_ORGANIZATION, ORGANIZATION);
        step.assertParameter(PARAM_DOCUMENT_ORGANIZATION_URL, ORGANIZATION_URL);
        step.assertParameter(PARAM_DOCUMENT_OUTPUT_FORMAT, "JSON");
    }

    private static void assertGitlabOutput(List<PipelineStep> invocations, Path outputBom) {
        assertTrue(invocations.stream().anyMatch(invocation -> invocation.hasProperty(OUTPUT_BOM_FILE, outputBom)),
                "No CycloneDX conversion writes " + outputBom + ":\n" + invocations);
    }
}
