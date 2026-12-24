package org.metaeffekt.kontinuum.runtime.testcases;

import org.junit.jupiter.api.Test;
import org.metaeffekt.kontinuum.runtime.models.shared.Stage;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.metaeffekt.kontinuum.runtime.models.shared.DefaultProcessorCatalog.ProcessorIds.INVENTORY_TO_CYCLONEDX;
import static org.metaeffekt.kontinuum.runtime.models.shared.DefaultProcessorCatalog.ProcessorIds.INVENTORY_TO_SPDX;

/**
 * Test case 0010 (configuration 02): SPDX generation is disabled, CycloneDX generation is enabled. The pipeline must
 * contain the CycloneDX conversions, but no SPDX conversion. Nothing is executed.
 */
class TestCase0010Config02Test extends AbstractTestCase {
    private static final String SPDX_POM = "convert/convert_inventory-to-spdx.xml";

    @Test
    void localPipeline_hasNoSpdxConversion() throws IOException {
        GeneratedPipeline pipeline = generateLocalPipeline();

        assertFalse(pipeline.toString().contains(INVENTORY_TO_SPDX.getValue()), pipeline.toString());
        assertFalse(pipeline.toString().contains(SPDX_POM), pipeline.toString());

        // the rest of the pipeline is still generated
        pipeline.step(Stage.PREPARE, INVENTORY_TO_CYCLONEDX, "a");
        pipeline.step(Stage.SUMMARIZE, INVENTORY_TO_CYCLONEDX, "b");
    }

    @Test
    void gitlabPipeline_hasNoSpdxConversion() throws IOException {
        GeneratedPipeline pipeline = generateGitlabPipeline();

        assertTrue(pipeline.findMavenInvocationsOfPom(SPDX_POM).isEmpty(), pipeline.toString());
        assertFalse(pipeline.findMavenInvocationsOfPom("convert/convert_inventory-to-cyclonedx.xml").isEmpty(),
                pipeline.toString());
    }
}
